# Release notes for one Play upload, generated from git history.
#
# Play shows a tester the "What's new" text of the exact versionCode they installed. supply
# reads it from `metadata/android/<locale>/changelogs/<versionCode>.txt` and falls back to
# `default.txt` — which is hand-written for a store release and was, before this file, what
# every internal upload carried: weeks of builds all claiming the same stale list.
#
# So `deploy_internal` (and `deploy_beta`) now write `<versionCode>.txt` into every locale before
# uploading, built from what changed since the previous upload:
#
# - The previous upload is the newest "chore(release): bump version" commit on HEAD's first-parent line.
#   Both deploy workflows push one after every successful upload (deploy.yml also tags it
#   `v<versionName>`), and they push it *after* the upload, so at generation time the newest one
#   reachable is always the previous build's. A tag is the fallback; the last 20 commits after that.
# - Each first-parent commit in the range is one change: a "Merge pull request #N" contributes the
#   PR title GitHub writes into its body, anything else its own subject. A branch build walks the
#   branch's own commits the same way.
# - Conventional-commit types decide the group (feat -> New, fix -> Fixed, the rest -> Changed);
#   chore, docs, ci, test, build, style and dependency bumps are dropped. A release holding only
#   those gets FALLBACK.
# - The text is fitted to Play's 500-character limit, counted in UTF-16 units as Play counts.
#
# The same English text goes into every locale. supply sends each locale's own file and only falls
# back to *that locale's* default.txt, so writing en-US alone would leave a German tester reading
# the stale German default.txt. English-but-current beats translated-but-wrong for a test build.
#
# Pure Ruby + git, no network: it runs inside the deploy lane on CI. Dry run against real history:
#
#     ruby fastlane/release_notes.rb                          # since the last upload, to HEAD
#     ruby fastlane/release_notes.rb --from A --to B --name 3.0.212
#
# Spec: ruby fastlane/release_notes_spec.rb
require "open3"

module ReleaseNotes
  PLAY_LIMIT = 500
  BUMP_SUBJECT = "chore(release): bump version".freeze
  FALLBACK = "Maintenance build: dependency updates and internal improvements, with no user-facing changes.".freeze
  DROPPED_TYPES = %w[chore docs doc ci test tests build style release deps].freeze
  # A fix to the CI or the docs is no more a tester's business than a ci: commit is.
  DROPPED_SCOPES = %w[deps deps-dev release ci docs test tests build].freeze
  GROUPS = [["feat", "New"], ["fix", "Fixed"], ["other", "Changed"]].freeze
  MAX_BULLET = 90
  CONVENTIONAL = /\A(?<type>[a-z]+)(?:\((?<scope>[^)]*)\))?!?:\s*(?<desc>.+)\z/i
  MERGE_PR = %r{\AMerge pull request #\d+ from \S+?/(?<branch>\S+)\z}

  Entry = Struct.new(:group, :text)

  module_function

  # One first-parent commit -> the line that describes it, or nil when it is not a change of its
  # own (a "Merge branch" sync, say).
  def title_for(subject, body)
    subject = subject.to_s.strip
    if (m = MERGE_PR.match(subject))
      return nil if m[:branch].start_with?("dependabot/")

      line = body.to_s.lines.map(&:strip).find { |l| !l.empty? }
      return line || branch_title(m[:branch])
    end
    return nil if subject.start_with?("Merge ")

    subject
  end

  # "feat/tasbih-mode-menu" -> "feat: tasbih mode menu", for a PR merged with an empty body.
  def branch_title(branch)
    type, rest = branch.split("/", 2)
    rest ? "#{type}: #{rest.tr('-_/', '   ')}" : branch.tr("-_", "  ")
  end

  # A title -> Entry, or nil when it is not something a tester needs to know about.
  def classify(title)
    title = title.to_s.gsub(/\[(deploy|skip ci)\]/i, "").strip
    return nil if title.empty?
    return nil if title.start_with?(BUMP_SUBJECT)
    return nil if title =~ /\Abump \S+ from \S+ to \S+/i # dependabot without a type prefix

    m = CONVENTIONAL.match(title)
    unless m
      return Entry.new("other", bullet(nil, title))
    end

    type = m[:type].downcase
    scope = m[:scope].to_s.strip
    return nil if DROPPED_TYPES.include?(type)
    return nil if DROPPED_SCOPES.include?(scope.downcase)
    return nil if m[:desc] =~ /\Abump \S+ from \S+ to \S+/i

    group = %w[feat fix].include?(type) ? type : "other"
    Entry.new(group, bullet(scope, m[:desc]))
  end

  def bullet(scope, desc)
    text = desc.to_s
               .gsub(/\s*\(#[^)]*\)/, "") # "(#722)", "(#1, #2)", "(#830 step 1)"
               .gsub(/\s+/, " ")
               .strip
    text = "#{label(scope)}: #{text}" if scope && !scope.empty?
    text = text[0].upcase + text[1..] unless text.empty?
    text.length > MAX_BULLET ? "#{text[0, MAX_BULLET - 1].rstrip}…" : text
  end

  # "quran" -> "Quran", "ui" -> "UI", "prayer,quran" -> "Prayer".
  def label(scope)
    word = scope.split(/[,\/]/).first.strip
    word.length <= 2 ? word.upcase : word[0].upcase + word[1..]
  end

  # Titles -> the text Play receives. New before Fixed before Changed, and newest first within
  # each; a bullet that would push the text past the limit is skipped and counted in the
  # "…and N more" line, so a long title cannot crowd out the short ones after it.
  def render(titles, version_name: nil, limit: PLAY_LIMIT)
    header = version_name ? "What's new in #{version_name}:" : "What's new:"
    entries = titles.filter_map { |t| classify(t) }.uniq(&:text)
    return "#{header}\n\n#{FALLBACK}" if entries.empty?

    ordered = GROUPS.flat_map { |key, _| entries.select { |e| e.group == key } }
    kept = ordered.each_with_object([]) do |entry, acc|
      trial = acc + [entry]
      acc << entry if play_length(compose(header, trial, ordered.length - trial.length)) <= limit
    end
    compose(header, kept, ordered.length - kept.length)
  end

  def compose(header, entries, hidden)
    sections = GROUPS.filter_map do |key, label|
      items = entries.select { |e| e.group == key }
      next if items.empty?

      "#{label}\n" + items.map { |e| "• #{e.text}" }.join("\n")
    end
    sections << "…and #{hidden} more #{hidden == 1 ? 'change' : 'changes'}." if hidden.positive?
    "#{header}\n\n#{sections.join("\n\n")}"
  end

  def play_length(text)
    text.encode("UTF-16LE").bytesize / 2
  end

  # ---- git -------------------------------------------------------------------------------

  def git(*args)
    out, status = Open3.capture2("git", *args)
    status.success? ? out.force_encoding("UTF-8") : nil
  end

  # The commit the previous upload was built from, or nil when there is none to find.
  # Searched from `to`'s first parent, so a `to` that is itself a bump commit is not its own
  # baseline. First-parent only: on dev that is dev's own upload sequence (the one the v* tags and
  # GitHub releases follow), and a merged PR's branch-build bump on the second parent does not
  # silently become the baseline. (git's default basic regex: BUMP_SUBJECT's parentheses are literal.)
  def previous_upload(to = "HEAD")
    bump = git("log", "-1", "--first-parent", "--format=%H", "--grep=^#{BUMP_SUBJECT}", "#{to}^").to_s.strip
    return bump unless bump.empty?

    tag = git("describe", "--tags", "--abbrev=0", "--match", "v[0-9]*", "#{to}^").to_s.strip
    tag.empty? ? nil : tag
  end

  # [subject, body] for each first-parent commit after `from`, up to and including `to`.
  def commits(from, to = "HEAD")
    range = from ? ["#{from}..#{to}"] : ["-20", to]
    raw = git("log", "--first-parent", "--format=%s%x1f%b%x1e", *range) || ""
    raw.split("\x1e").map(&:strip).reject(&:empty?).map { |rec| rec.split("\x1f", 2) }
  end

  def titles(from, to = "HEAD")
    commits(from, to).filter_map { |subject, body| title_for(subject, body) }
  end

  def generate(from: nil, to: "HEAD", version_name: nil)
    from ||= previous_upload(to)
    render(titles(from, to), version_name: version_name)
  end

  # Writes `<version_code>.txt` into every locale's changelogs folder; returns the paths written.
  def write(metadata_dir, version_code, text)
    Dir.children(metadata_dir).sort.filter_map do |locale|
      dir = File.join(metadata_dir, locale)
      next unless File.directory?(dir) && !locale.start_with?(".")

      path = File.join(dir, "changelogs", "#{version_code}.txt")
      Dir.mkdir(File.dirname(path)) unless File.directory?(File.dirname(path))
      File.write(path, "#{text}\n", encoding: "UTF-8")
      path
    end
  end
end

if $PROGRAM_NAME == __FILE__
  args = ARGV.each_slice(2).to_h
  from = args["--from"]
  to = args["--to"] || "HEAD"
  from ||= ReleaseNotes.previous_upload(to)
  warn "Range: #{from || '(last 20 commits)'}..#{to}"
  text = ReleaseNotes.render(ReleaseNotes.titles(from, to), version_name: args["--name"])
  puts text
  warn "(#{ReleaseNotes.play_length(text)}/#{ReleaseNotes::PLAY_LIMIT} UTF-16 units)"
end
