# Spec for fastlane/release_notes.rb — the per-upload "What's new" text.
#
# Before it existed every internal upload carried the hand-written default.txt, so a tester could
# not tell what any given build contained. These scenarios pin what reaches Play: which commits
# count, how they are grouped and worded, the 500-unit limit, and the range — from the previous
# upload's bump commit to HEAD. Run with: ruby fastlane/release_notes_spec.rb
#
# Plain Ruby, no gems, like version_bump_spec.rb beside it: git histories are built in throwaway
# repos so the spec does not depend on how much history the CI checkout fetched.

require "tmpdir"
require_relative "release_notes"

$failures = []

def check(name, actual, expected)
  ok = expected.is_a?(Regexp) ? actual.to_s.match?(expected) : actual == expected
  if ok
    puts "PASS #{name}"
  else
    $failures << name
    puts "FAIL #{name}\n  expected: #{expected.inspect}\n  actual:   #{actual.inspect}"
  end
end

def text_of(title)
  entry = ReleaseNotes.classify(title)
  entry && [entry.group, entry.text]
end

# ---- what counts, and how it reads --------------------------------------------------------

check("feat is New, scope becomes a label, PR refs go",
      text_of("feat(tasbih): counter style as a top-bar dropdown (#828)"),
      ["feat", "Tasbih: counter style as a top-bar dropdown"])
check("fix is Fixed; a multi-ref suffix goes too",
      text_of("fix(adhan): a swipe stays dismissed (#735, #736)"),
      ["fix", "Adhan: a swipe stays dismissed"])
check("a short scope is upper-cased", text_of("feat(ui): wavy ring (#830 step 1)"), ["feat", "UI: wavy ring"])
check("refactor and perf are Changed", text_of("refactor(quran): split the ViewModel")&.first, "other")
check("an untyped title is Changed, capitalised", text_of("tidy the reader"), ["other", "Tidy the reader"])
%w[chore docs ci test build style].each do |type|
  check("#{type}: is dropped", text_of("#{type}: something"), nil)
end
check("chore(deps) is dropped", text_of("chore(deps): bump hono from 4 to 5"), nil)
check("a fix to CI is dropped", text_of("fix(ci): name the real failure"), nil)
check("a bare dependabot title is dropped", text_of("Bump typescript from 5.9.3 to 7.0.2 in /worker"), nil)
check("the bump commit is dropped", text_of("chore(release): bump version [skip ci]"), nil)
check("the [deploy] marker is stripped", text_of("fix: crash on launch [deploy]"), ["fix", "Crash on launch"])
check("a long title is cut to one line",
      ReleaseNotes.classify("fix: #{'x' * 200}").text.length, ReleaseNotes::MAX_BULLET)

check("a PR merge contributes its title",
      ReleaseNotes.title_for("Merge pull request #828 from arshad-shah/feat/tasbih-mode-menu",
                             "feat(tasbih): counter style\n"),
      "feat(tasbih): counter style")
check("a PR merge with no body falls back to its branch",
      ReleaseNotes.title_for("Merge pull request #9 from arshad-shah/fix/crash-on-launch", ""),
      "fix: crash on launch")
check("a dependabot merge contributes nothing",
      ReleaseNotes.title_for("Merge pull request #824 from arshad-shah/dependabot/npm/x", "chore(deps): x"), nil)
check("a branch sync contributes nothing",
      ReleaseNotes.title_for("Merge remote-tracking branch 'origin/dev' into feat/x", ""), nil)

# ---- the rendered text ---------------------------------------------------------------------

check("grouped New, Fixed, Changed in that order",
      ReleaseNotes.render(["refactor: c", "fix: b", "feat: a"], version_name: "3.0.212"),
      "What's new in 3.0.212:\n\nNew\n• A\n\nFixed\n• B\n\nChanged\n• C")
check("a release of only chores gets the fallback",
      ReleaseNotes.render(["chore: x", "docs: y", "chore(deps): bump a from 1 to 2"]),
      "What's new:\n\n#{ReleaseNotes::FALLBACK}")
check("duplicates collapse", ReleaseNotes.render(["fix: b", "fix: b (#2)"]), "What's new:\n\nFixed\n• B")

many = (1..40).map { |i| "fix(area#{i}): something that broke in a fairly specific way, number #{i}" }
long = ReleaseNotes.render(many, version_name: "3.0.999")
check("forty fixes stay within Play's limit", ReleaseNotes.play_length(long) <= 500, true)
check("... and say how many were left out", long, /…and \d+ more changes\.\z/)

wide = ["feat: #{'ل' * 85}"] * 1 + (1..10).map { |i| "fix: 😀 #{i} #{'é' * 80}" }
check("the limit is counted in UTF-16 units, as Play counts",
      ReleaseNotes.play_length(ReleaseNotes.render(wide)) <= 500, true)

check("a long title does not crowd out the short ones after it",
      ReleaseNotes.render(["feat: #{'a' * 85}", "feat: #{'b' * 85}", "fix: short"], limit: 200),
      /• Aa+\n\nFixed\n• Short\n\n…and 1 more change\.\z/)

# ---- the range, from real git ----------------------------------------------------------------

def commit(msg)
  system("git", "-c", "user.email=s@example.com", "-c", "user.name=s",
         "commit", "--quiet", "--allow-empty", "-m", msg, out: File::NULL, err: File::NULL)
end

Dir.mktmpdir("release-notes-spec") do |dir|
  system("git", "init", "--quiet", "-b", "dev", dir, out: File::NULL, err: File::NULL)
  Dir.chdir(dir) do
    commit("feat: shipped in the previous build")
    commit("chore(release): bump version [skip ci]")
    system("git", "tag", "v3.0.1", out: File::NULL)
    commit("feat(quran): browse by juz")
    commit("docs: explain it")
    commit("fix: the widget crash")

    check("the baseline is the previous upload's bump commit",
          ReleaseNotes.previous_upload, `git rev-parse HEAD~3`.strip)
    check("only commits since that upload are described",
          ReleaseNotes.generate(version_name: "3.0.2"),
          "What's new in 3.0.2:\n\nNew\n• Quran: browse by juz\n\nFixed\n• The widget crash")

    # A dry run ending *at* a bump commit must not take that commit as its own baseline.
    commit("chore(release): bump version [skip ci]")
    check("a bump commit at the tip is not its own baseline",
          ReleaseNotes.previous_upload, `git rev-parse HEAD~4`.strip)

    meta = File.join(dir, "metadata")
    %w[en-US de-DE ar].each { |l| Dir.mkdir(File.join(meta, l).tap { |p| Dir.mkdir(meta) unless Dir.exist?(meta) }) }
    Dir.mkdir(File.join(meta, "en-US", "changelogs"))
    File.write(File.join(meta, "en-US", "changelogs", "default.txt"), "stale\n")
    written = ReleaseNotes.write(meta, 214, "What's new:\n\nFixed\n• X")
    check("a file per locale, changelogs folder created where missing", written.length, 3)
    check("written under the versionCode, beside default.txt",
          File.read(File.join(meta, "de-DE", "changelogs", "214.txt")), "What's new:\n\nFixed\n• X\n")
    check("default.txt is left alone",
          File.read(File.join(meta, "en-US", "changelogs", "default.txt")), "stale\n")
  end
end

# A PR whose branch had its own internal build carries that build's bump commit on the merge's
# second parent. dev's notes must still run from dev's previous upload, not from the branch's.
Dir.mktmpdir("release-notes-spec") do |dir|
  system("git", "init", "--quiet", "-b", "dev", dir, out: File::NULL, err: File::NULL)
  Dir.chdir(dir) do
    commit("chore(release): bump version [skip ci]")
    dev_bump = `git rev-parse HEAD`.strip
    system("git", "checkout", "--quiet", "-b", "feat/x", out: File::NULL, err: File::NULL)
    commit("feat(x): the branch's feature")
    commit("chore(release): bump version for internal build")
    system("git", "checkout", "--quiet", "dev", out: File::NULL, err: File::NULL)
    commit("fix: landed on dev meanwhile")
    system("git", "-c", "user.email=s@example.com", "-c", "user.name=s", "merge", "--quiet", "--no-ff",
           "-m", "Merge pull request #7 from arshad-shah/feat/x\n\nfeat(x): the branch's feature",
           "feat/x", out: File::NULL, err: File::NULL)
    check("a merged branch's own bump is not dev's baseline", ReleaseNotes.previous_upload, dev_bump)
    check("... so dev's notes cover the PR and what landed beside it",
          ReleaseNotes.generate, "What's new:\n\nNew\n• X: the branch's feature\n\nFixed\n• Landed on dev meanwhile")
  end
end

Dir.mktmpdir("release-notes-spec") do |dir|
  system("git", "init", "--quiet", "-b", "dev", dir, out: File::NULL, err: File::NULL)
  Dir.chdir(dir) do
    commit("feat: before any release")
    system("git", "tag", "v3.0.0", out: File::NULL)
    commit("fix: after the tag")
    check("with no bump commit, the newest release tag is the baseline",
          ReleaseNotes.generate, "What's new:\n\nFixed\n• After the tag")
  end
end

if $failures.empty?
  puts "\nAll release-notes scenarios passed."
  exit 0
else
  puts "\n#{$failures.length} scenario(s) failed:"
  $failures.each { |f| puts "  - #{f}" }
  exit 1
end
