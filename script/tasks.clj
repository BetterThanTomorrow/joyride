(ns tasks
  (:require [babashka.fs :as fs]
            [babashka.process :as p]
            [clojure.string :as string]
            [util]))

(defn ^:export package-pre-release! [{:keys [slug dry]}]
  (let [current-version (-> (util/sh false "node" "-p" "require('./package').version")
                            :out string/trim)
        slug (or slug (-> (util/sh false "git" "rev-parse" "--abbrev-ref" "HEAD")
                          :out string/trim))
        commit-id (-> (util/sh false "git" "rev-parse" "--short" "HEAD")
                      :out string/trim)
        random-slug (util/random-slug 2)
        slugged-branch (string/replace slug #"/" "-")
        version (str current-version "-" slugged-branch "-" commit-id "-" random-slug)
        package-name "joyride"
        vsix-file (str package-name "-" version ".vsix")]
    (println "Current version:" current-version)
    (println "HEAD Commit ID:" commit-id)
    (println "Packaging pre-release...")
    (util/shell dry "npm" "version" "--no-git-tag-version" version)
    (util/shell dry "npx" "vsce" "package" "--allow-star-activation" "--pre-release")
    (util/shell dry "npm" "version" "--no-git-tag-version" current-version)
    {:vsix-file vsix-file}))

(def ^:private release-extension-dir
  "Where `integration-test-release!` puts the release build, apart from the watch's out/."
  ".tmp/release-extension")

(defn- release-build!
  "Builds a release of shadow-cljs `build` with its output in `output-to`, under `release-extension-dir`."
  [build output-to]
  (util/shell false "npx" "shadow-cljs" "release" build "--config-merge"
              (pr-str {:output-to (str (fs/path release-extension-dir output-to))
                       :output-dir (str (fs/path release-extension-dir ".build" (name build)))})))

(defn- assemble-release-extension!
  "Builds a release of the extension in `release-extension-dir`, with the files a packaged
   Joyride has, so the build in out/ that the watch keeps stays as it is."
  []
  (fs/delete-tree release-extension-dir)
  (release-build! :extension "out/joyride.js")
  (release-build! :stdio-wrapper "dist/joyride-mcp-server.js")
  (fs/delete-tree (fs/path release-extension-dir ".build"))
  (fs/copy "package.json" release-extension-dir)
  (fs/copy-tree "assets" (fs/path release-extension-dir "assets")))

(defn ^:export integration-test-release!
  "Runs the integration tests against a release build of the extension, built apart from out/.
   `args` go to `npm run integration-test`, such as `--local`."
  [args]
  (assemble-release-extension!)
  (let [{:keys [exit]} (apply p/shell {:continue true}
                              "npm" "run" "integration-test" "--"
                              "--extension-path" release-extension-dir
                              args)]
    (System/exit exit)))
