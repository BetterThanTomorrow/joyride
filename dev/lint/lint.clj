(ns lint
  "Lints `src` and `test`, and checks each `joyride` finding type against the lines its fixture marks with `; R`."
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
  "Returns the rows of the `joyride` findings in `findings`, as a set per file and finding type."
  [findings]
  (->> findings
       (filter (comp joyride-type? :type))
       (reduce (fn [rows {:keys [filename row] finding-type :type}]
                 (update-in rows [filename finding-type] (fnil conj #{}) row))
               {})))

(defn- fixture-type
  "Returns the finding type the fixture `file` is for: `missing_await.cljs` is the fixture for `:joyride/missing-await`."
  [file]
  (keyword "joyride" (-> (.getName (io/file file))
                         (str/replace #"\.clj[cs]?$" "")
                         (str/replace "_" "-"))))

(defn- fixture-mismatch
  "Returns the marked rows `file` doesn't report with its own finding type, and the rows it reports unmarked or with another `joyride` type, or nil when they agree."
  [reported file]
  (let [own-type (fixture-type file)
        rows-by-type (get reported file {})
        other-rows-by-type (dissoc rows-by-type own-type)
        rows (get rows-by-type own-type #{})
        marked (marked-rows file)
        missing (set/difference marked rows)
        unexpected (into (set/difference rows marked) cat (vals other-rows-by-type))]
    (when (seq (concat missing unexpected))
      {:fixture/file file
       :fixture/missing (sort missing)
       :fixture/unexpected (sort unexpected)
       :fixture/other-types (sort (keys other-rows-by-type))})))

(defn- fixture-mismatches
  "Lints `files` with each of the finding `types` at `:warning`, and returns a mismatch per file whose findings differ from its marked rows."
  [files types]
  (let [levels {:linters (zipmap types (repeat {:level :warning}))}
        reported (reported-rows (:findings (lint files levels)))]
    (keep #(fixture-mismatch reported %) files)))

(defn- print-mismatch
  "Prints the rows a fixture's findings miss, the rows they report that they shouldn't, and the other finding types they report."
  [{:fixture/keys [file missing unexpected other-types]}]
  (println (str file ":") "missing" (vec missing) "unexpected" (vec unexpected)
           (if (seq other-types) (str "other types " (vec other-types)) "")))

(defn- unfixtured-types
  "Returns the finding types in `types` that no file in `files` is the fixture for."
  [types files]
  (sort (set/difference (set types) (set (map fixture-type files)))))

(defn- exit-code
  "Returns 1 when the lint `summary` counts a finding, a fixture mismatches, or a finding type has no fixture, else 0."
  [summary mismatches unfixtured]
  (if (or (failed? summary) (seq mismatches) (seq unfixtured)) 1 0))

(defn -main
  "Lints `src` and `test`, checks the fixtures, and exits with 1 when either fails."
  [& _args]
  (let [{:keys [summary config] :as result} (lint ["src" "test"] {})
        types (filter joyride-type? (keys (:linters config)))
        files (fixture-files fixtures-dir)
        mismatches (when (seq files)
                     (fixture-mismatches files types))
        unfixtured (unfixtured-types types files)]
    (kondo/print! result)
    (println "Fixtures:" (count files) "checked," (count mismatches) "failed")
    (run! print-mismatch mismatches)
    (when (seq unfixtured)
      (println "Finding types without a fixture:" (vec unfixtured)))
    (System/exit (exit-code summary mismatches unfixtured))))
