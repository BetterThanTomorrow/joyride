(ns fixtures.dropped-promise
  "Lines ending in `; R` get a `:joyride/dropped-promise` finding."
  {:clj-kondo/config '{:linters {:redundant-do {:level :off}
                                 :unused-private-var {:level :off}
                                 :unused-value {:level :off}
                                 :deprecated-var {:level :off}
                                 :joyride/dropped-promise {:level :warning}}}}
  (:require ["fs" :as fs]
            ["vscode" :as vscode]
            [cljs.test :refer [deftest is]]
            [promesa.core :as p]))

(defn write!+ [x] (js/Promise.resolve x))

;; Reported: a promise call in statement position

(defn fn-body [x]
  (write!+ x) ; R
  :done)

(defn- private-fn-body [x]
  (write!+ x) ; R
  nil)

(defn do-body [x]
  (do (write!+ x) ; R
      nil))

(defn let-body [x]
  (let [y (inc x)]
    (write!+ y) ; R
    y))

(defn when-body [x]
  (when x
    (write!+ x) ; R
    x))

(defn doseq-body [xs]
  (doseq [x xs]
    (write!+ x))) ; R

(defn dotimes-body [n]
  (dotimes [i n]
    (write!+ i))) ; R

(defn try-bodies [x]
  (try
    (write!+ x) ; R
    :ok
    (catch :default e
      (write!+ e) ; R
      nil)
    (finally
      (write!+ x)))) ; R

(defn tail-of-a-statement [x]
  (when x (write!+ x)) ; R
  nil)

(defn if-branches [x]
  (if x
    (write!+ 1) ; R
    (write!+ 2)) ; R
  nil)

(defn case-branches [x]
  (case x
    :a (write!+ 1) ; R
    (write!+ 2)) ; R
  nil)

(defn cond-branches [x]
  (cond
    (= x 1) (write!+ 1) ; R
    :else (write!+ 2)) ; R
  nil)

(defn nested-let-in-when [x]
  (when x
    (let [y x]
      (write!+ y) ; R
      y)))

(defn in-binding-value [x]
  (let [y (do (write!+ x) ; R
              x)]
    y))

(defn multi-arity
  ([x] (write!+ x) ; R
   x)
  ([x y] (write!+ y) ; R
   x))

(defn doto-steps [doc]
  (doto doc
    (.save))) ; R

(defn then-chain [x]
  (.then (write!+ x) (fn [_] :ok)) ; R
  nil)

(defn threaded-then [x]
  (-> (write!+ x) (.then (fn [_] :ok))) ; R
  nil)

(defn finally-chain [x]
  (.finally (write!+ x) (fn [] nil)) ; R
  nil)

(defn finally-without-catch [x]
  (.finally (.then (write!+ x) inc) (fn [] nil)) ; R
  nil)

(defn then-after-catch [x]
  (-> (write!+ x) ; R
      (p/catch (fn [e] e))
      (p/then (fn [_] (write!+ 1)))
      (p/finally (fn [] nil)))
  nil)

(defn promesa-calls [x]
  (p/then (write!+ x) (fn [_] :ok)) ; R
  (p/let [y (write!+ x)] y) ; R
  (p/rejected (js/Error. "boom")) ; R
  nil)

(defn thenables []
  (vscode/commands.executeCommand "setContext" "a" true) ; R
  (.showInformationMessage vscode/window "hi") ; R
  (vscode/workspace.fs.delete "x") ; R
  (fs/promises.rm "x") ; R
  nil)

(defn js-promise []
  (js/Promise. (fn [resolve _] (resolve 1))) ; R
  nil)

(defn in-a-callback [xs]
  (.forEach xs (fn [x]
                 (write!+ x) ; R
                 nil)))

(defn callback-statements+ [x]
  (p/then (write!+ x)
          (fn [y]
            (write!+ y) ; R
            y)))

(defn promesa-body-statement+ [x]
  (p/let [y (write!+ x)]
    (do (write!+ y) ; R
        y)))

(defn in-plain-fn-inside-async [xs]
  (^:async fn []
    (.forEach xs (fn [x]
                   (write!+ x) ; R
                   nil))))

(deftest dropped-in-a-test
  (write!+ 1) ; R
  (is true))

(defn letfn-body [x]
  (letfn [(g [y]
            (write!+ y) ; R
            y)]
    (g x)))

(defn fn-literal-statement [xs]
  (.map xs #(do (write!+ %) nil))) ; R

;; Reported: the tail of a callback whose caller ignores what it returns

(defn event-callback [emitter]
  (.on emitter "data" (fn [x] (write!+ x)))) ; R

(defn timeout-callback []
  (js/setTimeout #(write!+ 1) 10)) ; R

(defn vscode-event [x]
  (.onDidChangeConfiguration vscode/workspace (fn [_] (write!+ x)))) ; R

(defn executor-callback+ []
  (p/create (fn [resolve _]
              (resolve 1)
              (write!+ 1)))) ; R

;; Reported: a thrown-away map of a promise fn, also in ^:async fns

(defn mapped [xs arr]
  (mapv write!+ xs) ; R
  (map (^:async fn [x] x) xs) ; R
  (doall (map (^:async fn [x] x) xs)) ; R
  (map-indexed (^:async fn [_i x] x) xs) ; R
  (.map arr (^:async fn [x] x)) ; R
  (doseq [x xs]
    (mapv (fn [y] (write!+ y)) x)) ; R
  :done)

(defn ^:async mapped-in-async+ [xs]
  (mapv write!+ xs) ; R
  (await (write!+ 1)))

;; Not reported

(defn caught [x]
  (.catch (write!+ x) (fn [e] (js/console.error e)))
  (-> (write!+ x) (.then (fn [_] :ok)) (.catch (fn [e] e)))
  (p/catch (write!+ x) (fn [e] e))
  (p/handle (write!+ x) (fn [v e] (or v e)))
  (.then (write!+ x) (fn [_] :ok) (fn [e] e))
  (-> (write!+ x) (.then (fn [_] :ok) (fn [e] e)))
  (-> (write!+ x) (p/catch (fn [e] e)) (p/finally (fn [] nil)))
  (.finally (.catch (write!+ x) (fn [e] e)) (fn [] nil))
  nil)

(defn tail+ [x] (write!+ x))

(defn bound+ [x] (let [p (write!+ x)] p))

(defn argument+ [x] (js/Promise.all [(write!+ x)]))

(defn branch-tails+ [x] (if x (write!+ 1) (write!+ 2)))

(defn when-tail+ [x] (when x (write!+ x)))

(defn try-tail+ [x] (try (write!+ x) (catch :default _ (write!+ 0))))

(defn loop-tail+ [x] (loop [i x] (if (pos? i) (recur (dec i)) (write!+ i))))

(defn threaded-tail+ [x] (-> (write!+ x) (.then inc)))

(defn promesa-waits+ [x]
  (p/let [y (write!+ x)] (write!+ y) (write!+ y) y))

(defn promesa-do+ [x] (p/do (write!+ x) (write!+ x) :done))

(defn promesa-thread+ [x] (p/-> (write!+ x) (.then inc)))

(defn promesa-callback-tail+ [x] (p/then (write!+ x) (fn [y] (write!+ y))))

(defn not-a-promise [d] (p/resolve! d 1) nil)

(defn plain-calls [x] (println x) (inc x))

(defn in-comment [] (comment (write!+ 1) (write!+ 2)) nil)

(defn quoted [] '(do (write!+ 1) 2))

(defn returned-map [xs] (.map xs (fn [x] (write!+ x))))

(defn returned-fn-literal-map [xs] (.map xs #(write!+ %)))

(defn awaited-map+ [xs] (js/Promise.all (mapv (^:async fn [x] x) xs)))

(defn caught-callback []
  (js/setTimeout #(.catch (write!+ 1) identity) 10))

(defn async-callback [emitter]
  (.on emitter "data" (^:async fn [x] (await (write!+ x)))))

(defn plain-callback [server]
  (.on server "error" (fn [e] (js/console.error e))))

(defn unsuffixed-promise-fn [ctx x]
  (.setContext ctx "a" x)
  nil)
