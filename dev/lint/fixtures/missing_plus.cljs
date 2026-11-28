(ns fixtures.missing-plus
  "Lines ending in `; R` get a `:joyride/missing-plus` finding."
  {:clj-kondo/config '{:joyride/fixed-names #{fixtures.missing-plus/before}
                       :linters {:unused-private-var {:level :off}
                                 :joyride/missing-plus {:level :warning}}}}
  (:require ["vscode" :as vscode]
            [promesa.core :as p]))

(defn read+ [x] (js/Promise.resolve x))

;; Reported

(defn ^:async async-fn [x] ; R
  (await (read+ x)))

(defn ^{:async true} async-map-meta [x] ; R
  (await (read+ x)))

(defn- private-fn [x] ; R
  (read+ x))

(defn with-docstring ; R
  "Reads."
  [x]
  (read+ x))

(defn multi-arity ; R
  ([] (multi-arity 1))
  ([x] (read+ x)))

(defn tails [x] ; R
  (.then (read+ x) inc))

(defn caught [x] ; R
  (.catch (read+ x) identity))

(defn promesa [x] ; R
  (p/let [y (read+ x)] y))

(defn js-promise [x] ; R
  (js/Promise.resolve x))

(defn thenable [] ; R
  (vscode/commands.executeCommand "x"))

(defn file-system [uri] ; R
  (vscode/workspace.fs.stat uri))

(defn in-let [x] ; R
  (let [y (inc x)]
    (read+ y)))

(defn in-if [x] ; R
  (if x (read+ x) nil))

(defn in-cond [x] ; R
  (cond
    (pos? x) :positive
    :else (read+ x)))

(defn in-case [x] ; R
  (case x
    :a (read+ 1)
    nil))

(defn in-try [x] ; R
  (try
    (inc x)
    (catch :default _ (read+ x))))

(defn in-thread-first [x] ; R
  (-> (read+ x)
      (.then inc)))

(defn in-thread-last [xs] ; R
  (->> xs
       (mapv inc)
       js/Promise.resolve))

;; Not reported

(defn read-all+ [xs] (js/Promise.all (mapv read+ xs)))

(defn ^:async async-plus+ [x] (await (read+ x)))

(defn ^:export activate [x] (read+ x))

(defn before [x] (read+ x))

(defn returns-nil [x]
  (.catch (read+ x) identity)
  nil)

(defn returns-fn [x]
  (fn [] (read+ x)))

(defn returns-a-map [x]
  {:result (read+ x)})

(defn returns-an-async-fn []
  (^:async fn [x] (await (read+ x))))

(defn in-comment []
  (comment (read+ 1))
  nil)
