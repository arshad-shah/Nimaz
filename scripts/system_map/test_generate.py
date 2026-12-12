"""
Tests for scripts/system_map/generate.py.

Run: python3 -m pytest scripts/system_map -q     (CI runs `python3 -m pytest scripts/ -q`)
  or python3 -m unittest discover -s scripts/system_map

Most cases run against `testdata/mini.fixture`, a miniature repo with six modules whose every
fact is known: two boundary violations, one documented exception, a declared exception with no
edge, edges with and without import evidence, a ViewModel whose path ends in Room, a DataStore
and a network client, manifests with relative names, a Worker, a Glance widget, and a
commented-out dependency, include and destination that must not count. It is packed into one
file and expanded into a temp directory (see the file's header for why). The rule-mirror cases
run against the real `Conventions.kt`, with the same table as `ModuleBoundaryRuleTest`.
"""

from __future__ import annotations

import atexit
import io
import shutil
import sys
import tempfile
import unittest
from contextlib import redirect_stdout
from pathlib import Path

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))

import generate as g  # noqa: E402

REPO = HERE.parent.parent
FIXTURE = HERE / "testdata" / "mini.fixture"


def expand_fixture(bundle: Path, into: Path) -> Path:
    """Write each `=== path` section of `bundle` under `into`; returns `into`."""
    current, lines = None, []

    def flush():
        if current is not None:
            target = into / current
            target.parent.mkdir(parents=True, exist_ok=True)
            with open(target, "w", encoding="utf-8", newline="\n") as fh:
                fh.write("".join(lines))

    for line in bundle.read_text(encoding="utf-8").splitlines(keepends=True):
        if line.startswith("=== "):
            flush()
            current, lines = line[4:].strip(), []
        elif current is not None:
            lines.append(line)
    flush()
    return into


_TMP = Path(tempfile.mkdtemp(prefix="system-map-fixture-"))
atexit.register(shutil.rmtree, _TMP, True)
MINI = expand_fixture(FIXTURE, _TMP / "mini")


class MiniModel(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.model = g.build_model(MINI)
        cls.modules = {m["path"]: m for m in cls.model["modules"]}

    # ── modules ────────────────────────────────────────────────────────────────

    def test_modules_come_from_settings_and_ignore_commented_includes(self):
        self.assertEqual(sorted(self.modules), [":app", ":core:data", ":core:database",
                                                ":core:domain", ":feature:alpha", ":feature:beta"])

    def test_kind_plugins_and_aliases(self):
        app = self.modules[":app"]
        self.assertEqual(app["kind"], "app")
        self.assertEqual(app["plugins"], ["nimaz.android.application",
                                          "org.jetbrains.kotlin.plugin.serialization", "jacoco"])
        self.assertEqual(app["conditionalPlugins"], ["com.google.gms.google-services"])
        self.assertEqual(self.modules[":core:domain"]["plugins"], ["nimaz.jvm.library",
                                                                   "java-test-fixtures"])
        self.assertEqual(self.modules[":feature:beta"]["kind"], "feature")
        self.assertEqual(self.modules[":core:data"]["kind"], "core")

    def test_source_counts(self):
        self.assertEqual(self.modules[":core:data"]["ktFiles"], 4)
        self.assertEqual(self.modules[":app"]["lines"], 11)

    def test_coverage_floors_parsed_or_null(self):
        self.assertEqual(self.modules[":app"]["coverage"], {"lineFloor": 0.8, "branchFloor": None})
        self.assertEqual(self.modules[":feature:alpha"]["coverage"],
                         {"lineFloor": 0.8, "branchFloor": 0.6})
        self.assertEqual(self.modules[":core:data"]["coverage"],
                         {"lineFloor": None, "branchFloor": None})
        missing = {c["module"]: c["missing"]
                   for c in self.model["health"]["modulesWithoutCoverageFloors"]}
        self.assertEqual(missing[":app"], ["branchFloor"])
        self.assertNotIn(":feature:alpha", missing)

    def test_manifest_components(self):
        self.assertEqual(self.modules[":app"]["manifest"], {"present": True, "components": 4})
        self.assertEqual(self.modules[":feature:beta"]["manifest"], {"present": True, "components": 1})
        self.assertFalse(self.modules[":core:data"]["manifest"]["present"])

    # ── edges ──────────────────────────────────────────────────────────────────

    def test_edges_with_configuration_and_test_fixtures(self):
        app = [(e["to"], e["configuration"], e["testFixtures"], e["scope"])
               for e in self.model["edges"] if e["from"] == ":app"]
        self.assertIn((":core:domain", "testImplementation", True, "test"), app)
        self.assertIn((":feature:beta", "implementation", False, "main"), app)
        self.assertEqual(len(app), 6)

    def test_commented_dependencies_do_not_count(self):
        targets = {e["to"] for e in self.model["edges"]}
        self.assertNotIn(":core:ghost", targets)
        self.assertNotIn(":core:ghost2", targets)

    def test_api_configuration_kept(self):
        self.assertIn({"from": ":core:data", "to": ":core:domain", "configuration": "api",
                       "testFixtures": False, "scope": "main"}, self.model["edges"])

    # ── health ─────────────────────────────────────────────────────────────────

    def test_violations_use_the_parsed_sets(self):
        got = sorted((v["from"], v["to"]) for v in self.model["health"]["violations"])
        self.assertEqual(got, [(":feature:beta", ":core:database"),
                               (":feature:beta", ":feature:alpha")])

    def test_documented_exception_is_reported_not_violated(self):
        self.assertEqual([(e["from"], e["to"]) for e in self.model["health"]["exceptions"]],
                         [(":feature:alpha", ":core:data")])
        declared = {(x["from"], x["to"]): x["edgePresent"]
                    for x in self.model["health"]["rule"]["dataLayerExceptions"]}
        self.assertEqual(declared, {(":feature:alpha", ":core:data"): True,
                                    (":feature:gone", ":core:data"): False})

    def test_unused_edges(self):
        got = sorted((u["from"], u["to"]) for u in self.model["health"]["unusedEdges"])
        # :app imports nothing from :core:database; neither does :feature:beta or :core:database
        # from :core:domain. :app's star import of `com.example.di` — a package both :core:data
        # and :core:domain declare — is evidence for both (the conservative rule), so neither
        # :app → :core:data nor :app → :core:domain is flagged.
        self.assertEqual(got, [(":app", ":core:database"), (":core:database", ":core:domain"),
                               (":feature:beta", ":core:database")])

    def test_test_scope_edges_are_never_unused(self):
        for u in self.model["health"]["unusedEdges"]:
            self.assertNotEqual(u["configuration"], "testImplementation")

    # ── flows ──────────────────────────────────────────────────────────────────

    def test_viewmodel_flow_reaches_storage(self):
        (vm,) = self.model["flows"][":feature:alpha"]
        self.assertEqual(vm["viewModel"], "AlphaViewModel")
        self.assertEqual(vm["screens"], ["AlphaScreen"])  # not UnrelatedScreen, not the Graph
        nodes = {n["id"]: n for n in vm["nodes"]}
        edges = {tuple(e) for e in vm["edges"]}
        chain = ["com.example.feature.alpha.AlphaViewModel", "com.example.domain.ZakatUseCases",
                 "com.example.domain.ZakatRepository", "com.example.data.ZakatRepositoryImpl",
                 "com.example.database.ZakatDao"]
        for a, b in zip(chain, chain[1:]):
            self.assertIn((a, b), edges)
        kinds = {nodes[c]["kind"] for c in chain}
        self.assertEqual(kinds, {"viewmodel", "usecase", "port", "impl", "room"})
        self.assertEqual(nodes["com.example.data.SettingsStore"]["kind"], "datastore")
        self.assertEqual(nodes["com.example.data.ZakatRemote"]["kind"], "network")  # via Lazy<…>
        self.assertEqual(nodes["com.example.database.ZakatDao"]["module"], ":core:database")

    def test_flow_skips_plumbing(self):
        (vm,) = self.model["flows"][":feature:alpha"]
        names = {n["name"] for n in vm["nodes"]}
        for plumbing in ("Context", "SavedStateHandle", "Telemetry", "Unit"):
            self.assertNotIn(plumbing, names)

    def test_provides_returning_a_parameter_is_a_binding(self):
        b = next(b for b in self.model["di"]["bindings"] if b["type"] == "ZakatSettings")
        self.assertEqual((b["kind"], b["implementation"], b["via"]),
                         ("provides", "SettingsStore", "parameter"))

    def test_use_case_bundle(self):
        (u,) = self.model["di"]["useCaseBundles"]
        self.assertEqual((u["name"], u["builtFrom"], u["providedBy"]),
                         ("ZakatUseCases", ["ZakatRepository"], "UseCaseModule.provideZakatUseCases"))

    # ── entry points, navigation, storage ──────────────────────────────────────

    def test_entry_points_resolve_relative_names(self):
        eps = {(e["kind"], e["name"]): e for e in self.model["entryPoints"]}
        self.assertIn(("application", "com.example.app.App"), eps)
        self.assertIn(("activity", "com.example.app.MainActivity"), eps)
        self.assertIn(("service", "com.example.app.SyncService"), eps)  # no leading dot
        self.assertEqual(eps[("receiver", "com.example.feature.beta.BetaWidgetReceiver")]["declaredIn"],
                         ":feature:beta")
        # declared in :app's manifest, implemented in :feature:beta
        self.assertEqual(eps[("receiver", "com.example.feature.beta.BetaReceiver")]["sourceModule"],
                         ":feature:beta")
        self.assertIsNone(eps[("provider", "androidx.core.content.FileProvider")]["sourceModule"])

    def test_workers_and_glance_widgets(self):
        workers = [e["name"] for e in self.model["entryPoints"] if e["kind"] == "worker"]
        widgets = [e["name"] for e in self.model["entryPoints"] if e["kind"] == "glance-widget"]
        self.assertEqual(workers, ["com.example.feature.beta.BetaWorker"])
        self.assertEqual(widgets, ["com.example.feature.beta.BetaWidget"])

    def test_navigation_counts_ignore_comments(self):
        nav = self.model["navigation"]
        self.assertEqual(nav["routes"], 2)
        self.assertEqual(nav["registrations"], 1)
        self.assertEqual(nav["graphs"][0]["function"], "alphaGraph")

    def test_room_and_datastore(self):
        (db,) = self.model["storage"]["roomDatabases"]
        self.assertEqual((db["name"], db["version"], db["entities"]), ("AppDb", 7, 2))
        (ds,) = self.model["storage"]["dataStoreFiles"]
        self.assertEqual((ds["name"], ds["module"]), ("fixture_prefs", ":core:data"))


class RuleMirror(unittest.TestCase):
    """The ModuleBoundaryRuleTest table, against the real Conventions.kt."""

    @classmethod
    def setUpClass(cls):
        cls.rule = g.boundary_rule(REPO)

    def f(self, a, b):
        return self.rule.forbidden(a, b)

    def test_core_to_core_allowed(self):
        self.assertFalse(self.f(":core:common", ":core:domain"))
        self.assertFalse(self.f(":core:ui", ":core:common"))

    def test_core_may_not_reach_app_or_feature(self):
        self.assertTrue(self.f(":core:common", ":app"))
        self.assertTrue(self.f(":core:domain", ":app"))
        self.assertTrue(self.f(":core:audio", ":feature:prayer"))

    def test_feature_to_core_but_not_sideways(self):
        self.assertFalse(self.f(":feature:quran", ":core:ui"))
        self.assertFalse(self.f(":feature:quran", ":core:domain"))
        self.assertTrue(self.f(":feature:prayer", ":feature:tracker"))
        self.assertTrue(self.f(":feature:tracker", ":feature:prayer"))
        self.assertTrue(self.f(":feature:settings", ":app"))

    def test_app_may_depend_on_anything(self):
        self.assertFalse(self.f(":app", ":feature:quran"))
        self.assertFalse(self.f(":app", ":core:domain"))

    def test_not_self(self):
        for m in (":feature:widget", ":core:ui", ":app"):
            self.assertFalse(self.f(m, m))
        self.assertTrue(self.f(":feature:widget", ":feature:quran"))

    def test_path_segment_not_prefix(self):
        self.assertFalse(self.f(":coreutils", ":app"))
        self.assertFalse(self.f(":core:common", ":features"))
        self.assertFalse(self.f(":core:common", ":appkit"))

    def test_feature_may_not_reach_data_layer_or_rail(self):
        for target in (":core:data", ":core:datastore", ":core:database", ":core:rail"):
            self.assertTrue(self.f(":feature:quran", target))
            self.assertTrue(self.f(":feature:brand-new", target))

    def test_one_documented_exception(self):
        self.assertFalse(self.f(":feature:settings", ":core:data"))
        self.assertTrue(self.f(":feature:settings", ":core:datastore"))
        self.assertTrue(self.f(":feature:widget", ":core:data"))
        self.assertTrue(self.rule.is_exception(":feature:settings", ":core:data"))

    def test_core_keeps_data_layer_edges(self):
        self.assertFalse(self.f(":core:data", ":core:database"))
        self.assertFalse(self.f(":core:ui", ":core:rail"))


class ScratchRepo(unittest.TestCase):
    """Cases that write: each gets its own copy of the fixture."""

    def setUp(self):
        self.tmp = Path(tempfile.mkdtemp())
        self.root = self.tmp / "mini"
        shutil.copytree(MINI, self.root)

    def tearDown(self):
        shutil.rmtree(self.tmp, ignore_errors=True)

    def run_main(self, *args):
        out = io.StringIO()
        with redirect_stdout(out):
            code = g.main(["--root", str(self.root), *args])
        return code, out.getvalue()

    def drop_violations(self):
        """Remove the fixture's two forbidden edges, so `--check` has only staleness to judge."""
        build = self.root / "feature" / "beta" / "build.gradle.kts"
        text = build.read_text(encoding="utf-8")
        for line in ('    implementation(project(":core:database"))\n',
                     '    implementation(project(":feature:alpha"))\n'):
            self.assertIn(line, text)
            text = text.replace(line, "")
        build.write_text(text, encoding="utf-8", newline="\n")

    def test_check_fails_on_a_fresh_map_that_records_a_violation(self):
        # #707: a regenerated map listing "Violations (2)" used to pass --check, because --check
        # only compared files. The rule is the same one moduleBoundary enforces in Gradle.
        self.assertEqual(self.run_main()[0], 0)
        code, out = self.run_main("--check")
        self.assertEqual(code, 1)
        self.assertNotIn("stale", out)
        self.assertIn(":feature:beta -> :core:database (implementation)", out)
        self.assertIn(":feature:beta -> :feature:alpha (implementation)", out)

    def test_generation_is_deterministic(self):
        first = g.render_all(self.root)
        second = g.render_all(self.root)
        self.assertEqual(first, second)
        for text in first.values():
            self.assertNotIn(str(self.root), text)  # no absolute paths

    def test_check_passes_when_fresh_and_names_the_stale_output(self):
        self.drop_violations()
        self.assertEqual(self.run_main()[0], 0)
        self.assertEqual(self.run_main("--check")[0], 0)
        build = self.root / "feature" / "alpha" / "build.gradle.kts"
        build.write_text(build.read_text(encoding="utf-8").replace(
            'implementation(project(":core:data"))',
            'implementation(project(":core:data"))\n    implementation(project(":core:database"))'))
        code, out = self.run_main("--check")
        self.assertEqual(code, 1)
        for name in g.OUTPUTS:
            self.assertIn(f"docs/system-map/{name}", out)

    def test_check_fails_when_an_output_is_missing(self):
        self.run_main()
        (self.root / "docs" / "system-map" / "SYSTEM_MAP.md").unlink()
        code, out = self.run_main("--check")
        self.assertEqual(code, 1)
        self.assertIn("docs/system-map/SYSTEM_MAP.md", out)
        self.assertNotIn("system-map.json", out)

    def test_crlf_checkout_is_not_stale(self):
        self.drop_violations()
        self.run_main()
        p = self.root / "docs" / "system-map" / "SYSTEM_MAP.md"
        p.write_bytes(p.read_bytes().replace(b"\n", b"\r\n"))
        self.assertEqual(self.run_main("--check")[0], 0)

    def test_a_changed_rule_stops_generation(self):
        conv = self.root / g.CONVENTIONS
        conv.write_text(conv.read_text(encoding="utf-8").replace('from == to -> false', 'from == to -> true'))
        with self.assertRaises(g.GenerateError):
            g.build_model(self.root)

    def test_html_embeds_the_model_safely(self):
        html = g.render_all(self.root)["index.html"]
        self.assertNotIn("__SYSTEM_MAP__", html)
        self.assertNotIn("fonts.googleapis.com", html)
        payload = html.split('<script type="application/json" id="model">', 1)[1].split("</script>", 1)[0]
        self.assertNotIn("</", payload)


if __name__ == "__main__":
    unittest.main()
