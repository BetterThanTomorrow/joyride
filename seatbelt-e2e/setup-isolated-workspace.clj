#!/usr/bin/env bb

(require '[babashka.fs :as fs]
         '[babashka.process :refer [shell]])

(def seatbelt-e2e-dir (fs/parent *file*))
(def source-workspace (fs/path seatbelt-e2e-dir "workspace-1"))
(def temp-base (fs/path "/tmp" "joyride-test"))
(def temp-workspace (fs/path temp-base "workspace"))
(def temp-runner (fs/path temp-base "runner"))

(binding [*out* *err*]
  (println "Setting up isolated test environment...")
  (println "  Source workspace:" (str source-workspace))
  (println "  Source runner:" (str seatbelt-e2e-dir))
  (println "  Target base:" (str temp-base))

  (when (fs/exists? temp-base)
    (println "  Cleaning existing environment...")
    (fs/delete-tree temp-base))

  (println "  Copying workspace...")
  (fs/copy-tree source-workspace temp-workspace)

  (println "  Copying test runner...")
  (fs/create-dirs temp-runner)
  (doseq [file ["launch.js" "runTests.js"]]
    (fs/copy (fs/path seatbelt-e2e-dir file)
             (fs/path temp-runner file)))
  (fs/copy-tree (fs/path seatbelt-e2e-dir "calva-stub")
                (fs/path temp-runner "calva-stub"))

  (spit (str (fs/path temp-runner "package.json"))
        "{\"dependencies\": {\"@vscode/test-electron\": \"^2.4.1\", \"minimist\": \"^1.2.8\"}}")

  (println "  Installing workspace dependencies...")
  (shell {:dir (str temp-workspace)
          :out "/dev/null"}
         "npm install")

  (println "  Installing test runner dependencies...")
  (shell {:dir (str temp-runner)
          :out "/dev/null"}
         "npm install")

  (println "✓ Isolated test environment ready")
  (println "  Workspace:" (str temp-workspace))
  (println "  Runner:" (str temp-runner)))

;; Output the runner path to stdout for consumption by the test script
(println (str temp-runner))
