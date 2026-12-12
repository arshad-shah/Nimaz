#!/usr/bin/env python3
"""
System map generator.

Reads the repository — Gradle build files, manifests and Kotlin sources — and writes three
derived views of how Nimaz is wired:

    docs/system-map/system-map.json   the machine-readable model (the one source for the others)
    docs/system-map/SYSTEM_MAP.md     a markdown digest for agents
    docs/system-map/index.html        a self-contained viewer: the module map and a feature drill-in

Every number in them comes from parsing the code. Nothing is hand-kept: no review verdicts, no
PR statuses, no commit SHAs or timestamps (those would make every commit stale). Regeneration is
byte-stable, so `--check` can tell a stale output from a fresh one.

    python3 scripts/system_map/generate.py           # regenerate the three outputs
    python3 scripts/system_map/generate.py --check   # exit 1 naming each stale output

Pure Python 3 standard library, no Android toolchain — same spirit as `scripts/check_docs.py`.
See `docs/ARCHITECTURE.md` §2.2 for what each section of the model means.
"""

from __future__ import annotations

import argparse
import json
import os
import re
import sys
import xml.etree.ElementTree as ET
from dataclasses import dataclass, field
from pathlib import Path

SCHEMA_VERSION = 1

HERE = Path(__file__).resolve().parent
DEFAULT_ROOT = HERE.parent.parent
TEMPLATE = HERE / "viewer_template.html"
OUTPUT_DIR = Path("docs/system-map")
OUTPUTS = ("system-map.json", "SYSTEM_MAP.md", "index.html")

PRUNED_DIRS = {"build", ".git", ".gradle", ".idea", "node_modules", ".kotlin", "generated"}

# Configurations whose project dependency is on the module's main (shipping) classpath. Everything
# else is a test, tooling or profile edge. `unusedEdges` only judges main-scope edges.
MAIN_CONFIGURATIONS = {"api", "implementation", "compileOnly", "runtimeOnly"}

# Types a flow never expands: platform plumbing and seams every class takes, which would connect
# every ViewModel to every other one and say nothing about where data lives.
SKIP_TYPES = {
    "Telemetry", "Context", "Application", "Clock", "CoroutineDispatcher", "CoroutineScope",
    "SavedStateHandle", "StringProvider", "Json", "Int", "Long", "String", "Boolean", "Float",
    "Double", "Unit", "Any", "Byte", "Short", "Char",
}
# Wrappers whose type argument is the real dependency.
UNWRAP_GENERICS = {"Lazy", "Provider"}

# What a type's file imports tells us where its I/O goes. Checked in order.
NETWORK_IMPORTS = ("io.ktor.client", "okhttp3", "retrofit2", "java.net.HttpURLConnection",
                   "javax.net.ssl", "com.google.android.play.core.integrity",
                   "com.google.android.gms.nearby")
DATASTORE_IMPORTS = ("androidx.datastore",)
ROOM_IMPORTS = ("androidx.room",)
PREFS_IMPORTS = ("android.content.SharedPreferences",)
STORAGE_KINDS = ("room", "datastore", "prefs", "network")

MANIFEST_COMPONENTS = ("application", "activity", "activity-alias", "service", "receiver",
                       "provider")
ANDROID_NS = "{http://schemas.android.com/apk/res/android}"

# Annotations that may sit on a @Provides/@Binds function without being a qualifier.
NON_QUALIFIERS = {"Provides", "Binds", "Singleton", "Reusable", "IntoSet", "IntoMap",
                  "ElementsIntoSet", "JvmStatic", "OptIn", "Suppress", "ActivityScoped",
                  "ViewModelScoped", "ServiceScoped", "ActivityRetainedScoped", "Deprecated"}

# The body of `isForbiddenModuleDependency` this file mirrors, whitespace-normalised. If the
# Kotlin rule changes, the mirror below is wrong until someone updates it, so generation fails
# rather than reporting health against a rule the build no longer applies.
MIRRORED_RULE = (
    "when { from == to -> false from.startsWith(\":core:\") -> to == \":app\" || "
    "to.startsWith(\":feature:\") from.startsWith(\":feature:\") -> to == \":app\" || "
    "to.startsWith(\":feature:\") || (to in FEATURE_FORBIDDEN_CORE && (from to to) !in "
    "DATA_LAYER_EXCEPTIONS) else -> false }"
)
CONVENTIONS = Path(
    "build-logic/convention/src/main/kotlin/com/arshadshah/nimaz/buildlogic/Conventions.kt"
)


class GenerateError(SystemExit):
    """A precondition failed: the repo does not look the way this generator assumes."""


# ──────────────────────────────────────────────────────────────────────────────
# Text helpers
# ──────────────────────────────────────────────────────────────────────────────

def read(path: Path) -> str:
    return path.read_text(encoding="utf-8", errors="replace")


def rel(root: Path, path: Path) -> str:
    return path.relative_to(root).as_posix()


def strip_comments(src: str) -> str:
    """Kotlin/KTS source with `//` and `/* */` comments blanked; strings and newlines kept.

    The same approach as `check_docs.strip_kotlin_comments`, plus character literals, so a
    `'"'` does not open a string. Line structure survives, so line-anchored regexes still work.
    """
    out: list[str] = []
    i, n = 0, len(src)
    while i < n:
        ch = src[i]
        nxt = src[i + 1] if i + 1 < n else ""
        if ch == "/" and nxt == "/":
            j = src.find("\n", i)
            j = n if j < 0 else j
            out.append(" " * (j - i))
            i = j
        elif ch == "/" and nxt == "*":
            j = src.find("*/", i + 2)
            j = n if j < 0 else j + 2
            out.append("".join("\n" if c == "\n" else " " for c in src[i:j]))
            i = j
        elif ch == '"':
            if src.startswith('"""', i):
                j = src.find('"""', i + 3)
                j = n if j < 0 else j + 3
            else:
                j = i + 1
                while j < n and src[j] != '"' and src[j] != "\n":
                    j += 2 if src[j] == "\\" else 1
                j = min(j + 1, n)
            out.append(src[i:j])
            i = j
        elif ch == "'":
            j = i + 1
            while j < n and src[j] != "'" and src[j] != "\n":
                j += 2 if src[j] == "\\" else 1
            j = min(j + 1, n)
            out.append(src[i:j])
            i = j
        else:
            out.append(ch)
            i += 1
    return "".join(out)


OPEN = {"(": ")", "[": "]", "{": "}", "<": ">"}


def balanced(src: str, start: int) -> int:
    """Index just past the bracket group opening at `src[start]` (one of `( [ {`)."""
    stack = []
    i = start
    while i < len(src):
        ch = src[i]
        if ch == '"':
            j = i + 1
            while j < len(src) and src[j] != '"':
                j += 2 if src[j] == "\\" else 1
            i = j + 1
            continue
        if ch in "([{":
            stack.append(ch)
        elif ch in ")]}":
            if stack:
                stack.pop()
            if not stack:
                return i + 1
        i += 1
    return len(src)


def split_top_level(text: str, sep: str = ",") -> list[str]:
    """Split on `sep` outside any bracket (including `<>`) or string."""
    parts, depth, cur, i = [], 0, [], 0
    while i < len(text):
        ch = text[i]
        if ch == '"':
            j = i + 1
            while j < len(text) and text[j] != '"':
                j += 2 if text[j] == "\\" else 1
            cur.append(text[i:j + 1])
            i = j + 1
            continue
        if ch in "([{<":
            depth += 1
        elif ch in ")]}":
            depth -= 1
        elif ch == ">" and (i == 0 or text[i - 1] != "-"):
            depth -= 1
        if ch == sep and depth == 0:
            parts.append("".join(cur))
            cur = []
        else:
            cur.append(ch)
        i += 1
    parts.append("".join(cur))
    return [p.strip() for p in parts if p.strip()]


def block_after(src: str, marker_regex: str) -> str | None:
    """The `{ … }` body following the first match of `marker_regex`, or None."""
    m = re.search(marker_regex, src, re.M)
    if not m:
        return None
    brace = src.find("{", m.end() - 1)
    if brace < 0:
        return None
    return src[brace + 1:balanced(src, brace) - 1]


# ──────────────────────────────────────────────────────────────────────────────
# Modules and edges (settings.gradle.kts + every module build file)
# ──────────────────────────────────────────────────────────────────────────────

def included_modules(root: Path) -> list[str]:
    settings = strip_comments(read(root / "settings.gradle.kts"))
    paths = set()
    for call in re.finditer(r"\binclude\s*\(([^)]*)\)", settings):
        paths |= set(re.findall(r'"(:[^"]+)"', call.group(1)))
    if not paths:
        raise GenerateError("settings.gradle.kts includes no modules — is --root the repo root?")
    return sorted(paths)


def module_dir(root: Path, path: str) -> Path:
    return root.joinpath(*path.strip(":").split(":"))


def plugin_aliases(root: Path) -> dict[str, str]:
    """`libs.plugins.<alias>` accessor → plugin id, from gradle/libs.versions.toml."""
    toml = root / "gradle" / "libs.versions.toml"
    if not toml.exists():
        return {}
    text = read(toml)
    section = re.search(r"^\[plugins\]\s*$(.*?)(?=^\[|\Z)", text, re.M | re.S)
    out = {}
    for m in re.finditer(r'^([\w-]+)\s*=\s*\{[^}]*\bid\s*=\s*"([^"]+)"', section.group(1) if section else "", re.M):
        out[m.group(1).replace("-", ".").replace("_", ".")] = m.group(2)
    return out


def parse_plugins(build: str, aliases: dict[str, str]) -> tuple[list[str], list[str]]:
    body = block_after(build, r"^plugins\s*\{") or ""
    applied = []
    for line in body.splitlines():
        line = line.strip()
        if not line:
            continue
        m = re.match(r'id\(\s*"([^"]+)"\s*\)', line)
        if m:
            applied.append(m.group(1))
            continue
        m = re.match(r"alias\(\s*libs\.plugins\.([\w.]+)\s*\)", line)
        if m:
            applied.append(aliases.get(m.group(1), "libs.plugins." + m.group(1)))
            continue
        m = re.match(r'kotlin\(\s*"([^"]+)"\s*\)', line)
        if m:
            applied.append("org.jetbrains.kotlin." + m.group(1))
            continue
        m = re.match(r"`?([\w-]+)`?$", line)
        if m:
            applied.append(m.group(1))
    conditional = [
        aliases.get(m.group(1), "libs.plugins." + m.group(1))
        for m in re.finditer(r"apply\(\s*plugin\s*=\s*libs\.plugins\.([\w.]+)\.get\(\)", build)
    ]
    return applied, sorted(set(conditional))


def parse_edges(path: str, build: str) -> list[dict]:
    edges = []
    for m in re.finditer(
        r"\b(\w+)\s*\(\s*(testFixtures\s*\(\s*)?project\s*\(\s*(?:path\s*=\s*)?\"(:[^\"]+)\"", build
    ):
        configuration, fixtures, target = m.group(1), bool(m.group(2)), m.group(3)
        edges.append({"from": path, "to": target, "configuration": configuration,
                      "testFixtures": fixtures})
    # `com.android.test` modules name their target as a property, not a dependency.
    for m in re.finditer(r'\btargetProjectPath\s*=\s*"(:[^"]+)"', build):
        edges.append({"from": path, "to": m.group(1), "configuration": "targetProjectPath",
                      "testFixtures": False})
    return edges


def edge_scope(configuration: str) -> str:
    if configuration in MAIN_CONFIGURATIONS:
        return "main"
    if "test" in configuration.lower():
        return "test"
    return "other"


def parse_coverage(build: str) -> dict:
    body = block_after(build, r"\bnimazCoverage\s*\{")
    floors = {"lineFloor": None, "branchFloor": None}
    if body is None:
        return floors
    for key in floors:
        m = re.search(rf"\b{key}\s*(?:\.set\(\s*|=\s*)([0-9.]+)", body)
        if m:
            floors[key] = float(m.group(1))
    return floors


def module_kind(path: str, plugins: list[str]) -> str:
    if "com.android.test" in plugins:
        return "test"
    if "nimaz.android.application" in plugins or "com.android.application" in plugins:
        return "app"
    if path.startswith(":core:"):
        return "core"
    if path.startswith(":feature:"):
        return "feature"
    return "other"


# ──────────────────────────────────────────────────────────────────────────────
# Kotlin source index
# ──────────────────────────────────────────────────────────────────────────────

MODIFIERS = (r"(?:(?:public|internal|private|protected|data|abstract|open|sealed|enum|annotation|"
             r"value|inner|fun|expect|actual|inline|const|lateinit|override|suspend|operator|"
             r"infix|tailrec|external)\s+)*")
LEADING_ANNOTATIONS = r"(?:@[\w.]+(?:\([^)]*\))?\s+)*"
CLASS_DECL = re.compile(r"^" + LEADING_ANNOTATIONS + MODIFIERS +
                        r"(class|interface|object)\s+(\w+)", re.M)
TOP_LEVEL_MEMBER = re.compile(
    r"^" + LEADING_ANNOTATIONS + MODIFIERS +
    r"(fun|val|var|typealias)\s+(?:<[^>]*>\s*)?(?:[\w.<>?*, ]+\.)?(\w+)\s*(?:\(|:|=|by\b|<)",
    re.M,
)


@dataclass
class KtFile:
    path: str            # repo-relative, posix
    module: str
    package: str
    imports: dict        # alias/simple name -> fqn
    star_imports: list
    import_fqns: list
    text: str            # comment-stripped
    lines: int


@dataclass
class Decl:
    fqn: str
    name: str
    kind: str            # class | interface | object | fun | val | typealias
    abstract: bool
    file: KtFile
    offset: int = 0
    annotations: set = field(default_factory=set)


class SourceIndex:
    def __init__(self, root: Path, modules: dict[str, Path]):
        self.root = root
        self.files: list[KtFile] = []
        self.decls: dict[str, Decl] = {}
        self.by_simple: dict[str, list[str]] = {}
        self.packages: dict[str, set[str]] = {}     # package -> modules declaring it
        for path, mdir in sorted(modules.items()):
            for src_root in (mdir / "src" / "main" / "kotlin", mdir / "src" / "main" / "java"):
                if not src_root.is_dir():
                    continue
                # Sorted on the posix string: WindowsPath sorts case-insensitively, and the
                # outputs must be byte-identical whichever OS generates them.
                for f in sorted(src_root.rglob("*.kt"), key=lambda p: p.as_posix()):
                    if any(part in PRUNED_DIRS for part in f.relative_to(root).parts):
                        continue
                    self._add_file(f, path)
        for name in self.by_simple:
            self.by_simple[name].sort()

    def _add_file(self, f: Path, module: str) -> None:
        raw = read(f)
        text = strip_comments(raw)
        pkg_m = re.search(r"^\s*package\s+([\w.]+)", text, re.M)
        package = pkg_m.group(1) if pkg_m else ""
        imports, stars, fqns = {}, [], []
        for m in re.finditer(r"^\s*import\s+([\w.]+)(\.\*)?(?:\s+as\s+(\w+))?", text, re.M):
            if m.group(2):
                stars.append(m.group(1))
            else:
                imports[m.group(3) or m.group(1).rsplit(".", 1)[-1]] = m.group(1)
                fqns.append(m.group(1))
        kt = KtFile(rel(self.root, f), module, package, imports, stars, fqns, text,
                    len(raw.splitlines()))
        self.files.append(kt)
        self.packages.setdefault(package, set()).add(module)
        for m in CLASS_DECL.finditer(text):
            head = m.group(0)
            kind = m.group(1)
            abstract = kind == "interface" or re.search(r"\b(abstract|sealed)\s", head) is not None
            anns = set(re.findall(r"@([\w.]+)", head))
            anns |= self._annotations_above(text, m.start())
            self._declare(Decl(f"{package}.{m.group(2)}" if package else m.group(2), m.group(2),
                               kind, abstract, kt, m.start(), anns))
        for m in TOP_LEVEL_MEMBER.finditer(text):
            self._declare(Decl(f"{package}.{m.group(2)}" if package else m.group(2), m.group(2),
                               m.group(1), False, kt, m.start()))

    @staticmethod
    def _annotations_above(text: str, start: int) -> set:
        """Annotations on the lines directly above a declaration (stops at a blank line)."""
        anns = set()
        lines = text[:start].split("\n")[:-1]
        for line in reversed(lines):
            s = line.strip()
            if not s:
                break
            found = re.findall(r"^@([\w.]+)", s)
            if not found and not s.startswith((")", "]", "@")) and "=" not in s and "::" not in s:
                break
            anns |= set(found)
        return anns

    def _declare(self, d: Decl) -> None:
        if d.fqn in self.decls:
            return
        self.decls[d.fqn] = d
        self.by_simple.setdefault(d.name, []).append(d.fqn)

    # ── resolution ───────────────────────────────────────────────────────────

    def resolve(self, type_text: str, ctx: KtFile | None) -> str | None:
        """FQN of a type named in `ctx`, or None when it is not declared in the repo."""
        name = type_text.strip().rstrip("?").split("<", 1)[0].strip()
        if not name:
            return None
        if "." in name:
            if name in self.decls:
                return name
            head, _, rest = name.partition(".")
            outer = self.resolve(head, ctx)
            if outer and f"{outer}.{rest}" in self.decls:
                return f"{outer}.{rest}"
            name = name.rsplit(".", 1)[-1]
        if ctx is not None:
            if name in ctx.imports:
                fqn = ctx.imports[name]
                return fqn if fqn in self.decls else None
            same = f"{ctx.package}.{name}"
            if same in self.decls:
                return same
            for star in ctx.star_imports:
                if f"{star}.{name}" in self.decls:
                    return f"{star}.{name}"
        candidates = [c for c in self.by_simple.get(name, [])
                      if self.decls[c].kind in ("class", "interface", "object", "typealias")]
        if len(candidates) == 1:
            return candidates[0]
        return None

    def external_package(self, type_text: str, ctx: KtFile | None) -> str:
        """For a type not declared in the repo, the import that names it (or '')."""
        name = type_text.strip().rstrip("?").split("<", 1)[0].strip().rsplit(".", 1)[-1]
        if ctx is not None and name in ctx.imports:
            return ctx.imports[name]
        return ""


# ──────────────────────────────────────────────────────────────────────────────
# Constructors and parameters
# ──────────────────────────────────────────────────────────────────────────────

@dataclass
class Param:
    name: str
    type: str
    qualifier: str | None


def parse_params(text: str) -> list[Param]:
    params = []
    for raw in split_top_level(text):
        qualifier = None
        qm = re.search(r'@Named\(\s*"([^"]+)"\s*\)', raw)
        if qm:
            qualifier = f'@Named("{qm.group(1)}")'
        else:
            for ann in re.findall(r"@(?:param:|field:)?([\w.]+)", raw):
                if ann not in NON_QUALIFIERS and ann not in ("ApplicationContext", "ActivityContext",
                                                              "Assisted", "JvmSuppressWildcards"):
                    qualifier = "@" + ann
        cleaned = re.sub(r"@(?:param:|field:)?[\w.]+(?:\([^)]*\))?", "", raw)
        cleaned = re.sub(r"\b(?:private|protected|internal|public|override|vararg|val|var)\s+", "",
                         cleaned).strip()
        m = re.match(r"(\w+)\s*:\s*(.+)$", cleaned, re.S)
        if not m:
            continue
        type_text = split_top_level(m.group(2), "=")[0].strip() if "=" in m.group(2) else m.group(2)
        params.append(Param(m.group(1), " ".join(type_text.split()), qualifier))
    return params


def constructor_of(decl: Decl) -> tuple[list[Param], bool] | None:
    """Primary constructor params of a class, and whether it is `@Inject`. None if it has none."""
    text = decl.file.text
    m = re.compile(r"\b(?:class|object)\s+" + re.escape(decl.name) + r"\b").search(text, decl.offset)
    if not m:
        return None
    i = m.end()
    # type parameters
    while i < len(text) and text[i] in " \t":
        i += 1
    if i < len(text) and text[i] == "<":
        depth = 0
        while i < len(text):
            depth += text[i] == "<"
            depth -= text[i] == ">"
            i += 1
            if depth == 0:
                break
    head_end = i
    paren = text.find("(", i)
    if paren < 0:
        return None
    between = text[head_end:paren]
    # Only annotations, visibility and `constructor` may sit between the name and the `(`.
    if re.sub(r"@[\w.]+(?:\([^)]*\))?|\b(?:private|internal|protected|public|constructor)\b",
              "", between).strip():
        return None
    inject = "@Inject" in between or "@AssistedInject" in between
    end = balanced(text, paren)
    return parse_params(text[paren + 1:end - 1]), inject


def supertypes(decl: Decl) -> list[str]:
    """Simple names after a class header's `:` — stops at the body `{` or a blank line."""
    text = decl.file.text
    m = re.compile(r"\b(?:class|object|interface)\s+" + re.escape(decl.name) + r"\b").search(
        text, decl.offset)
    if not m:
        return []
    i = m.end()
    if i < len(text) and text[i] == "<":
        depth = 0
        while i < len(text):
            depth += text[i] == "<"
            depth -= text[i] == ">"
            i += 1
            if depth == 0:
                break
    head = re.match(r"(?:\s*@[\w.]+(?:\([^)]*\))?|\s*\b(?:private|internal|protected|public|"
                    r"constructor)\b)*\s*", text[i:])
    i += head.end()
    if i < len(text) and text[i] == "(":
        i = balanced(text, i)
    rest = re.match(r"\s*:\s*", text[i:])
    if not rest:
        return []
    tail = text[i + rest.end():]
    stop = min((p for p in (tail.find("{"), tail.find("\n\n"), len(tail)) if p >= 0))
    return [short(re.sub(r"\(.*", "", s, flags=re.S)) for s in split_top_level(tail[:stop])]


def dependency_type(type_text: str) -> str | None:
    """The type a parameter actually depends on: `Lazy<Foo>` → `Foo`; None for function types."""
    t = type_text.strip().rstrip("?")
    if "->" in t:
        return None
    m = re.match(r"([\w.]+)\s*<(.*)>$", t, re.S)
    if m and m.group(1).rsplit(".", 1)[-1] in UNWRAP_GENERICS:
        return dependency_type(m.group(2))
    return t


def short(type_text: str) -> str:
    return type_text.strip().rstrip("?").split("<", 1)[0].rsplit(".", 1)[-1]


# ──────────────────────────────────────────────────────────────────────────────
# Dependency injection
# ──────────────────────────────────────────────────────────────────────────────

def parse_bindings(index: SourceIndex) -> list[dict]:
    bindings = []
    for f in index.files:
        if "@Module" not in f.text:
            continue
        # Every @Module class in the file with its @InstallIn component; a binding belongs to the
        # nearest one above it.
        holders = []
        for hm in re.finditer(r"@Module\b([\s\S]*?)\b(?:class|object|interface)\s+(\w+)", f.text):
            comp = re.search(r"@InstallIn\(\s*(\w+)::class", hm.group(1))
            holders.append((hm.start(), hm.group(2), comp.group(1) if comp else None))
        for m in re.finditer(r"@(Binds|Provides)\b", f.text):
            above = [h for h in holders if h[0] < m.start()]
            holder = above[-1] if above else (None, None, None)
            fun = re.compile(r"\bfun\s+(?:<[^>]*>\s*)?(\w+)\s*\(").search(f.text, m.end())
            if not fun:
                continue
            annotations_text = f.text[m.end():fun.start()]
            if re.search(r"@(Binds|Provides)\b", annotations_text):
                continue
            paren = fun.end() - 1
            close = balanced(f.text, paren)
            params = parse_params(f.text[paren + 1:close - 1])
            rest = f.text[close:]
            rm = re.match(r"\s*:\s*", rest)
            if not rm:
                continue
            # return type runs to `=` or `{` at depth 0
            j, depth = rm.end(), 0
            while j < len(rest):
                c = rest[j]
                if c in "<(":
                    depth += 1
                elif c in ">)":
                    depth -= 1
                elif depth == 0 and c in "={\n":
                    if c != "\n" or rest[rm.end():j].strip():
                        break
                j += 1
            return_type = " ".join(rest[rm.end():j].split())
            body = rest[j:]
            if body.startswith("{"):
                body = body[:balanced(body, 0)]
            else:
                # an expression body ends where the next declaration starts
                nxt = re.search(r"\n\s*(?:@\w+|(?:override\s+|abstract\s+)?fun\s)", body)
                body = body[:nxt.start()] if nxt else body
            qualifiers = _named(annotations_text)
            kind = m.group(1).lower()
            impl_fqn, impl_name, via = None, None, None
            if kind == "binds" and params:
                impl_name = short(params[0].type)
                impl_fqn = index.resolve(params[0].type, f)
                via = "binds"
            elif kind == "provides":
                impl_name, impl_fqn, via = _provided_implementation(index, f, body, params,
                                                                    return_type)
            type_fqn = index.resolve(return_type, f)
            bindings.append({
                "kind": kind,
                "type": short(return_type),
                "typeText": return_type,
                "typeFqn": type_fqn,
                "qualifier": qualifiers,
                "implementation": impl_name,
                "implementationFqn": impl_fqn,
                "via": via,
                "dependsOn": [short(p.type) for p in params],
                "dependsOnFqn": [index.resolve(p.type, f) for p in params],
                "declaredIn": f.module,
                "diModule": holder[1],
                "component": holder[2],
                "function": fun.group(1),
                "file": f.path,
            })
    bindings.sort(key=lambda b: (b["declaredIn"], b["diModule"] or "", b["function"],
                                 b["typeText"], b["file"]))
    return bindings


def _named(annotations_text: str) -> str | None:
    m = re.search(r'@Named\(\s*"([^"]+)"\s*\)', annotations_text)
    if m:
        return f'@Named("{m.group(1)}")'
    for ann in re.findall(r"@([\w.]+)", annotations_text):
        if ann.rsplit(".", 1)[-1] not in NON_QUALIFIERS and not ann.startswith("androidx."):
            return "@" + ann
    return None


def _provided_implementation(index, f, body, params, return_type):
    """What a @Provides function hands out: a constructor call, a parameter, or a factory."""
    by_name = {p.name: p for p in params}
    if body.startswith("{"):
        m = re.search(r"\breturn\s+(\w+)\s*(\(|\{|\n|$)", body)
    else:
        m = re.match(r"\s*=\s*(\w+)\s*(\(|\{|\n|$)", body)
    if m:
        token = m.group(1)
        if token in by_name:
            p = by_name[token]
            return short(p.type), index.resolve(p.type, f), "parameter"
        if token[:1].isupper() and m.group(2) in ("(", "{"):
            if token != short(return_type):
                return token, index.resolve(token, f), "constructor"
            return None, None, "constructor"
    return None, None, "factory"


def use_case_bundles(index: SourceIndex, bindings: list[dict]) -> list[dict]:
    provided = {b["typeFqn"]: b for b in bindings if b["typeFqn"]}
    out = []
    for fqn, d in sorted(index.decls.items()):
        if d.kind != "class" or not d.name.endswith("UseCases"):
            continue
        if fqn in provided:
            b = provided[fqn]
            built_from = b["dependsOn"]
            source = f'{b["diModule"]}.{b["function"]}'
        else:
            ctor = constructor_of(d)
            if not ctor or not ctor[1]:
                built_from, source = [], None
            else:
                built_from = [short(p.type) for p in ctor[0]]
                source = "@Inject constructor"
        out.append({"name": d.name, "fqn": fqn, "module": d.file.module,
                    "builtFrom": built_from, "providedBy": source})
    return out


# ──────────────────────────────────────────────────────────────────────────────
# Flows — ViewModel → use cases/seams → ports → implementations → storage
# ──────────────────────────────────────────────────────────────────────────────

class FlowBuilder:
    MAX_DEPTH = 8

    def __init__(self, index: SourceIndex, bindings: list[dict]):
        self.index = index
        # interface FQN -> binding (the unqualified one wins; qualified ones are kept as extra)
        self.bound: dict[str, dict] = {}
        for b in bindings:
            if b["typeFqn"] and (b["typeFqn"] not in self.bound or not b["qualifier"]):
                self.bound[b["typeFqn"]] = b
        self.implementations = {b["implementationFqn"] for b in bindings if b["implementationFqn"]}

    def kind_of(self, fqn: str | None, ext_import: str) -> str:
        if fqn is None:
            for prefixes, kind in ((ROOM_IMPORTS, "room"), (DATASTORE_IMPORTS, "datastore"),
                                   (PREFS_IMPORTS, "prefs"), (NETWORK_IMPORTS, "network")):
                if ext_import.startswith(prefixes):
                    return kind
            return "external"
        d = self.index.decls[fqn]
        if "HiltViewModel" in d.annotations:
            return "viewmodel"
        if d.name.endswith(("UseCase", "UseCases")):
            return "usecase"
        if "Dao" in d.annotations or "Database" in d.annotations or "RoomDatabase" in d.file.text[d.offset:d.offset + 400]:
            return "room"
        imports = d.file.import_fqns
        if "preferencesDataStore(" in d.file.text or "DataStoreFactory.create" in d.file.text:
            return "datastore"
        if any(i.startswith(PREFS_IMPORTS) for i in imports) and "getSharedPreferences" in d.file.text:
            return "prefs"
        if any(i.startswith(NETWORK_IMPORTS) for i in imports):
            return "network"
        if d.abstract:
            return "port"
        if fqn in self.implementations:
            return "impl"
        return "engine"

    def children(self, fqn: str) -> list[tuple[str, KtFile]]:
        d = self.index.decls[fqn]
        b = self.bound.get(fqn)
        if d.name.endswith("UseCases") and b:
            # Built by a @Provides function: its parameters are what the bundle is made of.
            ctx = self._file(b["file"])
            return [(t, ctx) for t in b["dependsOn"]]
        if d.abstract:
            return [(b["implementationFqn"], None)] if b and b["implementationFqn"] else []
        if b and b["implementationFqn"] and b["implementationFqn"] != fqn:
            return [(b["implementationFqn"], None)]
        ctor = constructor_of(d)
        if not ctor:
            return []
        return [(p.type, d.file) for p in ctor[0]]

    def _file(self, path: str) -> KtFile:
        for f in self.index.files:
            if f.path == path:
                return f
        raise KeyError(path)

    def node(self, type_text: str, ctx: KtFile | None) -> tuple[str, dict] | None:
        dep = dependency_type(type_text)
        if dep is None:
            return None
        name = short(dep)
        if name in SKIP_TYPES or not name[:1].isupper():
            return None
        fqn = dep if dep in self.index.decls else self.index.resolve(dep, ctx)
        if fqn is None:
            ext = self.index.external_package(dep, ctx)
            return "ext:" + (ext or name), {"id": "ext:" + (ext or name), "name": name,
                                              "kind": self.kind_of(None, ext), "module": None}
        d = self.index.decls[fqn]
        return fqn, {"id": fqn, "name": d.name, "kind": self.kind_of(fqn, ""),
                     "module": d.file.module}

    def build(self, vm_fqn: str) -> dict:
        nodes: dict[str, dict] = {}
        edges: set[tuple[str, str]] = set()
        vm = self.index.decls[vm_fqn]
        nodes[vm_fqn] = {"id": vm_fqn, "name": vm.name, "kind": "viewmodel",
                         "module": vm.file.module}
        ctor = constructor_of(vm)
        frontier = [(vm_fqn, p.type, vm.file, 1) for p in (ctor[0] if ctor else [])]
        expanded = set()
        while frontier:
            parent, type_text, ctx, depth = frontier.pop(0)
            got = self.node(type_text, ctx)
            if got is None:
                continue
            nid, info = got
            if nid == parent:
                continue
            nodes.setdefault(nid, info)
            edges.add((parent, nid))
            if nid in expanded or nid.startswith("ext:") or depth >= self.MAX_DEPTH:
                continue
            expanded.add(nid)
            if info["kind"] in STORAGE_KINDS:
                continue
            for child_type, child_ctx in self.children(nid):
                frontier.append((nid, child_type, child_ctx, depth + 1))
        return {
            "nodes": sorted(nodes.values(), key=lambda n: n["id"]),
            "edges": sorted([list(e) for e in edges]),
        }


def flows(index: SourceIndex, bindings: list[dict]) -> dict:
    builder = FlowBuilder(index, bindings)
    out: dict[str, list] = {}
    for fqn, d in sorted(index.decls.items()):
        if "HiltViewModel" not in d.annotations or d.kind != "class":
            continue
        word = re.compile(r"\b" + re.escape(d.name) + r"\b")
        screens = sorted(
            f.path.rsplit("/", 1)[-1][:-3]
            for f in index.files
            if f.module == d.file.module and f is not d.file and "@Composable" in f.text
            and not f.path.endswith("Graph.kt") and word.search(f.text)
        )
        graph = builder.build(fqn)
        out.setdefault(d.file.module, []).append({
            "viewModel": d.name,
            "fqn": fqn,
            "file": d.file.path,
            "screens": screens,
            **graph,
        })
    for vms in out.values():
        vms.sort(key=lambda v: v["viewModel"])
    return out


# ──────────────────────────────────────────────────────────────────────────────
# Entry points
# ──────────────────────────────────────────────────────────────────────────────

def entry_points(root: Path, modules: dict, namespaces: dict, index: SourceIndex) -> list[dict]:
    out = []
    for path, mdir in sorted(modules.items()):
        manifest = mdir / "src" / "main" / "AndroidManifest.xml"
        if not manifest.exists():
            continue
        tree = ET.parse(manifest)
        ns = namespaces.get(path) or tree.getroot().get("package") or ""
        for el in tree.getroot().iter():
            if el.tag not in MANIFEST_COMPONENTS:
                continue
            name = el.get(ANDROID_NS + "name")
            if not name:
                continue
            if name.startswith("."):
                name = ns + name
            elif "." not in name:
                name = f"{ns}.{name}"
            decl = index.decls.get(name)
            out.append({
                "kind": el.tag,
                "name": name,
                "declaredIn": path,
                "sourceModule": decl.file.module if decl else None,
                "exported": el.get(ANDROID_NS + "exported"),
            })
    for fqn, d in sorted(index.decls.items()):
        if "HiltWorker" in d.annotations and d.kind == "class":
            out.append({"kind": "worker", "name": fqn, "declaredIn": d.file.module,
                        "sourceModule": d.file.module, "exported": None})
        if d.kind == "class" and "GlanceAppWidget" in supertypes(d):
            out.append({"kind": "glance-widget", "name": fqn, "declaredIn": d.file.module,
                        "sourceModule": d.file.module, "exported": None})
    out.sort(key=lambda e: (e["kind"], e["name"], e["declaredIn"]))
    return out


# ──────────────────────────────────────────────────────────────────────────────
# Navigation and storage
# ──────────────────────────────────────────────────────────────────────────────

def navigation(index: SourceIndex) -> dict:
    routes_files = [f for f in index.files if f.path.endswith("/navigation/Routes.kt")]
    route_names = set()
    for f in routes_files:
        route_names |= set(re.findall(r"^\s+data (?:object|class) (\w+)", f.text, re.M))
    graphs = []
    for f in index.files:
        tagged = len(re.findall(r"\btaggedComposable<Route\.", f.text))
        bare = len(re.findall(r"(?<![\w.])composable<Route\.", f.text))
        if not tagged and not bare:
            continue
        fn = re.search(r"\bfun\s+NavGraphBuilder\.(\w+)\s*\(", f.text)
        graphs.append({"module": f.module, "file": f.path,
                       "function": fn.group(1) if fn else None,
                       "registrations": tagged, "bareComposable": bare})
    graphs.sort(key=lambda g: (g["module"], g["file"]))
    return {
        "routesFile": routes_files[0].path if len(routes_files) == 1 else None,
        "routes": len(route_names),
        "graphs": graphs,
        "registrations": sum(g["registrations"] for g in graphs),
    }


def constants(index: SourceIndex) -> dict[str, str]:
    out = {}
    for f in index.files:
        for m in re.finditer(r"\bconst\s+val\s+(\w+)\s*(?::\s*\w+\s*)?=\s*(\d+|\"[^\"]*\"|\w+)\b\"?",
                             f.text):
            out.setdefault(m.group(1), m.group(2).strip('"'))
    return out


def storage(index: SourceIndex) -> dict:
    consts = constants(index)

    def value(token: str):
        seen = 0
        while token in consts and seen < 5:
            token, seen = consts[token], seen + 1
        return int(token) if token.isdigit() else token

    dbs = []
    for f in index.files:
        for m in re.finditer(r"@Database\s*\(", f.text):
            close = balanced(f.text, m.end() - 1)
            args = f.text[m.end():close - 1]
            ent = re.search(r"\bentities\s*=\s*\[", args)
            entities = (re.findall(r"(\w+)::class", args[ent.end():balanced(args, ent.end() - 1)])
                        if ent else [])
            views = re.search(r"\bviews\s*=\s*\[", args)
            view_list = (re.findall(r"(\w+)::class", args[views.end():balanced(args, views.end() - 1)])
                         if views else [])
            ver = re.search(r"\bversion\s*=\s*(\w+)", args)
            cls = re.compile(r"\bclass\s+(\w+)").search(f.text, close)
            dbs.append({"name": cls.group(1) if cls else None, "module": f.module, "file": f.path,
                        "version": value(ver.group(1)) if ver else None,
                        "entities": len(entities), "views": len(view_list)})
    stores = []
    for f in index.files:
        for m in re.finditer(r"\bval\s+(?:[\w.]+\.)?(\w+)\s*(?::[^=\n]*)?\s*by\s+preferencesDataStore\(\s*"
                             r"(?:name\s*=\s*)?(\"[^\"]+\"|\w+)", f.text):
            name = m.group(2).strip('"')
            stores.append({"name": str(value(name)) if not m.group(2).startswith('"') else name,
                           "property": m.group(1), "module": f.module, "file": f.path})
    return {"roomDatabases": sorted(dbs, key=lambda d: d["file"]),
            "dataStoreFiles": sorted(stores, key=lambda s: s["name"])}


# ──────────────────────────────────────────────────────────────────────────────
# Health — the build's own module-boundary rule, mirrored
# ──────────────────────────────────────────────────────────────────────────────

@dataclass
class BoundaryRule:
    feature_forbidden_core: set
    data_layer_exceptions: set

    def forbidden(self, frm: str, to: str) -> bool:
        if frm == to:
            return False
        if frm.startswith(":core:"):
            return to == ":app" or to.startswith(":feature:")
        if frm.startswith(":feature:"):
            return (to == ":app" or to.startswith(":feature:")
                    or (to in self.feature_forbidden_core and (frm, to) not in self.data_layer_exceptions))
        return False

    def is_exception(self, frm: str, to: str) -> bool:
        return (frm != to and frm.startswith(":feature:") and to in self.feature_forbidden_core
                and (frm, to) in self.data_layer_exceptions)


def boundary_rule(root: Path) -> BoundaryRule:
    path = root / CONVENTIONS
    if not path.exists():
        raise GenerateError(f"{CONVENTIONS} not found — cannot mirror the module-boundary rule")
    src = strip_comments(read(path))
    fn = re.search(r"fun\s+isForbiddenModuleDependency\s*\([^)]*\)\s*:\s*Boolean\s*=\s*", src)
    if not fn:
        raise GenerateError(f"isForbiddenModuleDependency not found in {CONVENTIONS}")
    brace = src.find("{", fn.end())
    body = " ".join(src[fn.end():balanced(src, brace)].split())
    if body != MIRRORED_RULE:
        raise GenerateError(
            "isForbiddenModuleDependency in Conventions.kt no longer matches the rule mirrored in "
            "scripts/system_map/generate.py (BoundaryRule.forbidden and MIRRORED_RULE).\n"
            f"  Kotlin now says: {body}\n"
            "  → update BoundaryRule.forbidden to the new rule, then MIRRORED_RULE to this text."
        )
    forbidden = re.search(r"val\s+FEATURE_FORBIDDEN_CORE\s*=\s*setOf\(([^)]*)\)", src)
    exceptions = re.search(r"val\s+DATA_LAYER_EXCEPTIONS\s*=\s*setOf\(", src)
    if not forbidden or not exceptions:
        raise GenerateError("FEATURE_FORBIDDEN_CORE / DATA_LAYER_EXCEPTIONS not found in Conventions.kt")
    exc_body = src[exceptions.end() - 1:balanced(src, exceptions.end() - 1)]
    return BoundaryRule(
        set(re.findall(r'"(:[^"]+)"', forbidden.group(1))),
        set(re.findall(r'"(:[^"]+)"\s+to\s+"(:[^"]+)"', exc_body)),
    )


def import_providers(index: SourceIndex, fqn: str, namespaces: dict[str, str]) -> set[str] | None:
    """Modules that could provide the symbol an import names; None for a library import."""
    owner = {ns: m for m, ns in namespaces.items() if ns}
    pkg, _, last = fqn.rpartition(".")
    if last in ("R", "BuildConfig") and pkg in owner:
        return {owner[pkg]}
    parts = fqn.split(".")
    for cut in range(len(parts) - 1, 0, -1):
        package = ".".join(parts[:cut])
        if package in index.packages:
            symbol = f"{package}.{parts[cut]}"
            if symbol in index.decls:
                return {index.decls[symbol].file.module}
            return set(index.packages[package])
    return None


def unused_edges(index: SourceIndex, edges: list[dict], namespaces: dict[str, str]) -> list[dict]:
    """Main-scope edges with no import evidence that the depending module uses the target.

    Conservative: an import whose package several modules declare, and which cannot be pinned to
    one declaration, counts as evidence for every one of them. So does any same-package reference
    to a symbol the target declares (Kotlin needs no import for those).
    """
    files_by_module: dict[str, list[KtFile]] = {}
    for f in index.files:
        files_by_module.setdefault(f.module, []).append(f)
    symbols_by_pkg_module: dict[tuple[str, str], set[str]] = {}
    for d in index.decls.values():
        symbols_by_pkg_module.setdefault((d.file.package, d.file.module), set()).add(d.name)
    used: dict[str, set[str]] = {}
    for module, files in files_by_module.items():
        evidence = set()
        for f in files:
            for imp in f.import_fqns + [s + ".*" for s in f.star_imports]:
                target = imp[:-2] if imp.endswith(".*") else imp
                providers = (set(index.packages.get(target, ())) if imp.endswith(".*")
                             else import_providers(index, target, namespaces))
                evidence |= providers or set()
            for other in index.packages.get(f.package, ()):
                if other == module:
                    continue
                names = symbols_by_pkg_module.get((f.package, other), set())
                if names and re.search(r"\b(" + "|".join(map(re.escape, sorted(names))) + r")\b", f.text):
                    evidence.add(other)
        used[module] = evidence
    out = []
    for e in edges:
        if e["scope"] != "main" or e["from"] == e["to"]:
            continue
        if not files_by_module.get(e["to"]):
            continue  # a module with no Kotlin sources cannot be judged by imports
        if e["to"] not in used.get(e["from"], set()):
            out.append({"from": e["from"], "to": e["to"], "configuration": e["configuration"]})
    return out


# ──────────────────────────────────────────────────────────────────────────────
# The model
# ──────────────────────────────────────────────────────────────────────────────

def build_model(root: Path) -> dict:
    root = root.resolve()
    aliases = plugin_aliases(root)
    paths = included_modules(root)
    mdirs = {p: module_dir(root, p) for p in paths}
    missing = [p for p, d in mdirs.items() if not (d / "build.gradle.kts").exists()]
    if missing:
        raise GenerateError("modules in settings.gradle.kts with no build.gradle.kts: " + ", ".join(missing))

    index = SourceIndex(root, mdirs)
    modules, edges, namespaces = [], [], {}
    for p in paths:
        build = strip_comments(read(mdirs[p] / "build.gradle.kts"))
        plugins, conditional = parse_plugins(build, aliases)
        ns = re.search(r'\bnamespace\s*=\s*"([^"]+)"', build)
        namespaces[p] = ns.group(1) if ns else None
        files = [f for f in index.files if f.module == p]
        manifest = mdirs[p] / "src" / "main" / "AndroidManifest.xml"
        entries = 0
        if manifest.exists():
            entries = sum(1 for el in ET.parse(manifest).getroot().iter()
                          if el.tag in MANIFEST_COMPONENTS[1:])
        modules.append({
            "path": p,
            "dir": rel(root, mdirs[p]),
            "kind": module_kind(p, plugins),
            "plugins": plugins,
            "conditionalPlugins": conditional,
            "namespace": namespaces[p],
            "ktFiles": len(files),
            "lines": sum(f.lines for f in files),
            "coverage": parse_coverage(build),
            "manifest": {"present": manifest.exists(), "components": entries},
        })
        for e in parse_edges(p, build):
            e["scope"] = edge_scope(e["configuration"])
            edges.append(e)
    edges.sort(key=lambda e: (e["from"], e["to"], e["configuration"], e["testFixtures"]))
    known = set(paths)
    unknown = sorted({e["to"] for e in edges} - known)
    if unknown:
        raise GenerateError("build files depend on modules settings.gradle.kts does not include: "
                            + ", ".join(unknown))

    rule = boundary_rule(root)
    violations = [dict(e) for e in edges if rule.forbidden(e["from"], e["to"])]
    exceptions = [dict(e) for e in edges if rule.is_exception(e["from"], e["to"])]
    present = {(e["from"], e["to"]) for e in edges}
    bindings = parse_bindings(index)
    model = {
        "schemaVersion": SCHEMA_VERSION,
        "generator": "scripts/system_map/generate.py",
        "modules": modules,
        "edges": edges,
        "health": {
            "rule": {
                "source": CONVENTIONS.as_posix(),
                "featureForbiddenCore": sorted(rule.feature_forbidden_core),
                "dataLayerExceptions": [
                    {"from": a, "to": b, "edgePresent": (a, b) in present}
                    for a, b in sorted(rule.data_layer_exceptions)
                ],
            },
            "violations": violations,
            "exceptions": exceptions,
            "unusedEdges": unused_edges(index, edges, namespaces),
            "modulesWithoutCoverageFloors": [
                {"module": m["path"],
                 "missing": [k for k in ("lineFloor", "branchFloor") if m["coverage"][k] is None]}
                for m in modules
                if m["kind"] != "test" and None in m["coverage"].values()
            ],
        },
        "entryPoints": entry_points(root, mdirs, namespaces, index),
        "di": {"bindings": bindings, "useCaseBundles": use_case_bundles(index, bindings)},
        "flows": flows(index, bindings),
        "navigation": navigation(index),
        "storage": storage(index),
    }
    return model


# ──────────────────────────────────────────────────────────────────────────────
# Renderers
# ──────────────────────────────────────────────────────────────────────────────

def render_json(model: dict) -> str:
    return json.dumps(model, indent=1, sort_keys=True, ensure_ascii=False) + "\n"


def render_html(model: dict, template: str) -> str:
    payload = json.dumps(model, sort_keys=True, ensure_ascii=False, separators=(",", ":"))
    payload = payload.replace("</", "<\\/").replace("<!--", "<\\!--")
    if "__SYSTEM_MAP__" not in template:
        raise GenerateError("viewer_template.html has no __SYSTEM_MAP__ placeholder")
    return template.replace("__SYSTEM_MAP__", payload)


def _pct(v):
    return "—" if v is None else f"{v:.2f}"


def render_markdown(model: dict) -> str:
    L: list[str] = []
    w = L.append
    mods = model["modules"]
    health = model["health"]
    w("# Nimaz — System map (generated)")
    w("")
    w("> **GENERATED — do not edit; run `python3 scripts/system_map/generate.py`.**")
    w("> Every fact here is parsed from the build files, manifests and Kotlin sources.")
    w("> `python3 scripts/system_map/generate.py --check` fails CI when this file is stale.")
    w(f"> Model schema version {model['schemaVersion']} · {len(mods)} Gradle modules · "
      f"machine-readable form: [`system-map.json`](system-map.json) · viewer: `index.html`.")
    w("")
    w("## Modules")
    w("")
    w("| Module | Kind | Plugins | .kt files | Lines | Line floor | Branch floor | Manifest components |")
    w("|---|---|---|---:|---:|---:|---:|---:|")
    for m in mods:
        plugins = ", ".join(f"`{p}`" for p in m["plugins"])
        if m["conditionalPlugins"]:
            plugins += " (+ conditional " + ", ".join(f"`{p}`" for p in m["conditionalPlugins"]) + ")"
        w(f"| `{m['path']}` | {m['kind']} | {plugins} | {m['ktFiles']} | {m['lines']} | "
          f"{_pct(m['coverage']['lineFloor'])} | {_pct(m['coverage']['branchFloor'])} | "
          f"{m['manifest']['components'] if m['manifest']['present'] else '—'} |")
    w("")
    w("## Module dependencies")
    w("")
    w("Main scope (`api` / `implementation` / `compileOnly` / `runtimeOnly`):")
    w("")
    by_from: dict[str, list[str]] = {}
    other: dict[str, list[str]] = {}
    for e in model["edges"]:
        label = f"`{e['to']}`" + ("" if e["configuration"] == "implementation" else f" ({e['configuration']})")
        if e["testFixtures"]:
            label = f"`{e['to']}` (testFixtures, {e['configuration']})"
        (by_from if e["scope"] == "main" else other).setdefault(e["from"], []).append(label)
    for frm in sorted(by_from):
        w(f"- `{frm}` → " + ", ".join(by_from[frm]))
    w("")
    w("Test and tooling scope:")
    w("")
    for frm in sorted(other):
        w(f"- `{frm}` → " + ", ".join(other[frm]))
    w("")
    w("## Health")
    w("")
    w(f"Rule mirrored from `{health['rule']['source']}` (`isForbiddenModuleDependency`): "
      "`:core:*` never depends on `:app` or `:feature:*`; `:feature:*` never depends on `:app`, "
      "another `:feature:*`, or " + ", ".join(f"`{m}`" for m in health["rule"]["featureForbiddenCore"])
      + " — except the documented pairs in `DATA_LAYER_EXCEPTIONS`.")
    w("")
    w(f"- **Violations ({len(health['violations'])}):** "
      + (", ".join(f"`{v['from']}` → `{v['to']}` ({v['configuration']})" for v in health["violations"]) or "none"))
    w(f"- **Documented exceptions ({len(health['exceptions'])}):** "
      + (", ".join(f"`{v['from']}` → `{v['to']}` ({v['configuration']})" for v in health["exceptions"]) or "none"))
    stale = [x for x in health["rule"]["dataLayerExceptions"] if not x["edgePresent"]]
    if stale:
        w("- **Declared exceptions with no edge:** "
          + ", ".join(f"`{x['from']}` → `{x['to']}`" for x in stale))
    w(f"- **Main-scope edges with no import evidence ({len(health['unusedEdges'])}):** "
      + (", ".join(f"`{u['from']}` → `{u['to']}`" for u in health["unusedEdges"]) or "none"))
    w(f"- **Modules missing a coverage floor ({len(health['modulesWithoutCoverageFloors'])}):** "
      + (", ".join(f"`{c['module']}` ({', '.join(c['missing'])})"
                   for c in health["modulesWithoutCoverageFloors"]) or "none"))
    w("")
    w("An edge with no import evidence is not proof the edge is unneeded — a module can need one "
      "for Hilt aggregation or resources alone. It is the list to look at first.")
    w("")
    w("## Entry points")
    w("")
    w("| Kind | Class | Declared in | Source module |")
    w("|---|---|---|---|")
    for e in model["entryPoints"]:
        w(f"| {e['kind']} | `{e['name']}` | `{e['declaredIn']}` | "
          f"{'`' + e['sourceModule'] + '`' if e['sourceModule'] else 'library'} |")
    w("")
    nav = model["navigation"]
    w("## Navigation")
    w("")
    w(f"{nav['routes']} `Route` declarations in `{nav['routesFile']}`; "
      f"{nav['registrations']} `taggedComposable` registrations:")
    w("")
    for g in nav["graphs"]:
        bare = f", **{g['bareComposable']} bare `composable`**" if g["bareComposable"] else ""
        w(f"- `{g['module']}` · `{g['function'] or g['file']}` — {g['registrations']}{bare}")
    w("")
    st = model["storage"]
    w("## Storage")
    w("")
    for d in st["roomDatabases"]:
        w(f"- Room `{d['name']}` (`{d['module']}`) — version {d['version']}, "
          f"{d['entities']} entities, {d['views']} views")
    for s in st["dataStoreFiles"]:
        w(f"- DataStore `{s['name']}` (`{s['module']}`, `{s['file'].rsplit('/', 1)[-1]}`)")
    w("")
    di = model["di"]
    w("## Dependency injection")
    w("")
    w(f"{len(di['bindings'])} `@Binds`/`@Provides` bindings. Interface → implementation:")
    w("")
    for b in di["bindings"]:
        if not b["implementation"]:
            continue
        q = f" {b['qualifier']}" if b["qualifier"] else ""
        w(f"- `{b['type']}`{q} → `{b['implementation']}` "
          f"({b['kind']}, `{b['declaredIn']}` `{b['diModule']}`)")
    w("")
    w("Use-case bundles and what each is built from:")
    w("")
    for u in di["useCaseBundles"]:
        w(f"- `{u['name']}` ← " + (", ".join(f"`{x}`" for x in u["builtFrom"]) or "nothing")
          + (f" — `{u['providedBy']}`" if u["providedBy"] else ""))
    w("")
    w("## Data flows")
    w("")
    w("Per `@HiltViewModel`: the screens that name it, then its constructor dependencies down to "
      "storage. `[kind · module]` after each node; a node already expanded above is marked `↑`.")
    w("")
    for module in sorted(model["flows"]):
        w(f"### `{module}`")
        w("")
        for vm in model["flows"][module]:
            nodes = {n["id"]: n for n in vm["nodes"]}
            kids: dict[str, list[str]] = {}
            for a, b in vm["edges"]:
                kids.setdefault(a, []).append(b)
            w(f"- **`{vm['viewModel']}`** — screens: "
              + (", ".join(f"`{s}`" for s in vm["screens"]) or "none name it"))
            seen = set()

            def walk(nid, depth):
                n = nodes[nid]
                mark = " ↑" if nid in seen else ""
                w("  " * depth + f"- `{n['name']}` [{n['kind']} · {n['module'] or 'library'}]{mark}")
                if nid in seen:
                    return
                seen.add(nid)
                for c in sorted(kids.get(nid, []), key=lambda x: nodes[x]["name"]):
                    walk(c, depth + 1)

            for c in sorted(kids.get(vm["fqn"], []), key=lambda x: nodes[x]["name"]):
                walk(c, 1)
        w("")
    return "\n".join(L).rstrip("\n") + "\n"


def render_all(root: Path, model: dict | None = None) -> dict[str, str]:
    model = model if model is not None else build_model(root)
    return {
        "system-map.json": render_json(model),
        "SYSTEM_MAP.md": render_markdown(model),
        "index.html": render_html(model, read(TEMPLATE)),
    }


def normalise(text: str) -> str:
    return text.replace("\r\n", "\n")


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description=__doc__,
                                     formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--check", action="store_true",
                        help="regenerate in memory; exit 1 naming any stale output")
    parser.add_argument("--root", type=Path, default=DEFAULT_ROOT, help=argparse.SUPPRESS)
    args = parser.parse_args(argv)
    # A Windows console is often cp1252; a message must never crash the check it reports.
    for stream in (sys.stdout, sys.stderr):
        if hasattr(stream, "reconfigure"):
            stream.reconfigure(errors="replace")
    root = args.root.resolve()
    out_dir = root / OUTPUT_DIR
    model = build_model(root)
    rendered = render_all(root, model)
    if args.check:
        stale = []
        for name, text in rendered.items():
            path = out_dir / name
            if not path.exists() or normalise(read(path)) != text:
                stale.append((OUTPUT_DIR / name).as_posix())
        if stale:
            print("System map is stale - the wiring changed but these outputs were not regenerated:")
            for s in stale:
                print(f"  - {s}")
            print("-> run `python3 scripts/system_map/generate.py` and commit the result.")
            return 1
        # The same rule moduleBoundary enforces in Gradle (#707). Checked here too because this
        # step needs no toolchain, so a forbidden edge fails the docs lane in seconds, and because
        # an up-to-date map that *records* a violation is the one case staleness cannot catch.
        violations = model["health"]["violations"]
        if violations:
            print("System map is up to date, but it records module-boundary violations:")
            for v in violations:
                print(f"  - {v['from']} -> {v['to']} ({v['configuration']})")
            print("-> :core:* never depends on :feature:* or :app, and no :feature:* depends on")
            print("   another :feature:* or on the data layer. See docs/ARCHITECTURE.md section 2.")
            return 1
        print(f"System map is up to date ({len(rendered)} outputs).")
        return 0
    out_dir.mkdir(parents=True, exist_ok=True)
    for name, text in rendered.items():
        with open(out_dir / name, "w", encoding="utf-8", newline="\n") as fh:
            fh.write(text)
    print(f"Wrote {', '.join((OUTPUT_DIR / n).as_posix() for n in rendered)}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
