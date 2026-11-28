(ns lint
  "Lints `src` and `test`, and checks the `joyride` linters' findings against the lines their fixtures mark with `; R`."
  (:require [clj-kondo.core :as kondo]
            [clojure.java.io :as io]
            [clojure.set :as set]
            [clojure.string :as str]))

(def ^:private fixtures-dir "dev/lint/fixtures")

(defn- lint
  "Lints `paths` with the project config, and `config` merged on top, without the home config or the cache."
  [paths config]
  (kondo/run! {:lint paths
               :config [config]
               :cache false
               :repro true}))

(defn- failed?
  "Returns true when the lint `summary` counts any finding, info level included."
  [{:keys [info warning error]}]
  (pos? (+ info warning error)))

(defn- joyride-type?
  "Returns true when the keyword `k` is in the `joyride` namespace."
  [k]
  (= "joyride" (some-> k namespace)))

(defn- fixture-files
  "Returns the paths of the Clojure files in `dir`, sorted."
  [dir]
  (->> (file-seq (io/file dir))
       (filter #(.isFile ^java.io.File %))
       (map str)
       (filter #(re-find #"\.clj[cs]?$" %))
       sort))

(defn- marked-rows
  "Returns the numbers of the lines in `file` that end in `; R`."
  [file]
  (->> (str/split-lines (slurp file))
       (keep-indexed (fn [i line]
                       (when (str/ends-with? (str/trimr line) "; R")
                         (inc i))))
       set))

(defn- reported-rows
  "Returns the rows of the `joyride` findings in `findings`, as a set per file."
  [findings]
  (->> findings
       (filter (comp joyride-type? :type))
       (reduce (fn [rows {:keys [filename row]}]
                 (update rows filename (fnil conj #{}) row))
               {})))

(defn- fixture-mismatch
  "Returns the marked rows `file` doesn't report and the rows it reports unmarked, or nil when they agree."
  [reported file]
  (let [marked (marked-rows file)
        rows (get reported file #{})
        missing (set/difference marked rows)
        unexpected (set/difference rows marked)]
    (when (seq (concat missing unexpected))
      {:fixture/file file
       :fixture/missing (sort missing)
       :fixture/unexpected (sort unexpected)})))

(defn- fixture-mismatches
  "Lints `files` with every `joyride` linter in `config` at `:warning`, and returns a mismatch per file whose reported rows differ from its marked rows."
  [files config]
  (let [levels {:linters (zipmap (filter joyride-type? (keys (:linters config)))
                                 (repeat {:level :warning}))}
        reported (reported-rows (:findings (lint files levels)))]
    (keep #(fixture-mismatch reported %) files)))

(defn- print-mismatch
  "Prints the rows a fixture's findings miss, and the rows they report unmarked."
  [{:fixture/keys [file missing unexpected]}]
  (println (str file ":") "missing" (vec missing) "unexpected" (vec unexpected)))

(defn -main
  "Lints `src` and `test`, checks the fixtures, and exits with 1 when either fails."
  [& _args]
  (let [{:keys [summary config] :as result} (lint ["src" "test"] {})
        files (fixture-files fixtures-dir)
        mismatches (when (seq files)
                     (fixture-mismatches files config))]
    (kondo/print! result)
    (println "Fixtures:" (count files) "checked," (count mismatches) "failed")
    (run! print-mismatch mismatches)
    (System/exit (if (or (failed? summary) (seq mismatches)) 1 0))))
