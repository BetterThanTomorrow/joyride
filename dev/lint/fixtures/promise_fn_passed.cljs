(ns fixtures.promise-fn-passed
  "Lines ending in `; R` get a `:joyride/promise-fn-passed` finding."
  {:clj-kondo/config '{:linters {:unused-value {:level :off}
                                 :joyride/promise-fn-passed {:level :warning}}}}
  (:require ["vscode" :as vscode]
            [promesa.core :as p]))

(defn write!+ [x] (js/Promise.resolve x))

;; Reported

(defn async-fns-to-receivers [!a m xs arr]
  (swap! !a (^:async fn [s] s)) ; R
  (swap! !a (fn ^:async named [s] s)) ; R
  (swap-vals! !a (^:async fn [s] s)) ; R
  (swap! !a update :k (^:async fn [v] v)) ; R
  (swap! !a update-in [:k :j] (^:async fn [v] v)) ; R
  (swap! !a (^{:async true} fn [s] s)) ; R
  [(update m :k (^:async fn [v] v)) ; R
   (update-in m [:k] (^:async fn [v] v)) ; R
   (-> m (update :k (^:async fn [v] v))) ; R
   (reduce (^:async fn [acc x] (+ acc x)) 0 xs) ; R
   (reduce-kv (^:async fn [acc _k _v] acc) {} m) ; R
   (sort-by (^:async fn [x] x) xs) ; R
   (group-by (^:async fn [x] x) xs) ; R
   (mapcat (^:async fn [x] x) xs)] ; R
  (run! (^:async fn [x] x) xs) ; R
  (.forEach arr (^:async fn [x] x)) ; R
  (-> arr (.forEach (^:async fn [x] x))) ; R
  :done)

(defn promise-fns-to-receivers [!a xs]
  (swap! !a update :k write!+) ; R
  (swap! !a #(write!+ %)) ; R
  (swap! !a (fn [s] (or s (write!+ s)))) ; R
  (run! (fn [x] (write!+ x)) xs) ; R
  (run! (partial write!+ 1) xs) ; R
  (run! #(vscode/workspace.fs.delete %) xs) ; R
  (.forEach xs (fn [x] (p/let [y x] (write!+ y)))) ; R
  :done)

(defn in-nested-fns [!a xs]
  [(fn [_]
     (swap! !a (^:async fn [s] s))) ; R
   (run! #(swap! !a (^:async fn [s] (assoc s :x %))) xs)]) ; R

(defn edge-cases [!a xs]
  (swap! !a (fn ^:async multi ([s] s) ([s x] (assoc s :x x)))) ; R
  (reduce (^:async fn [[a _] x] (+ a x)) 0 xs)) ; R

;; Not reported

(defn where-async-fns-belong [!a m xs arr]
  (vscode/commands.registerCommand "id" (^:async fn [] nil))
  (.onDidChangeConfiguration vscode/workspace (^:async fn [e] e))
  (js/setTimeout (^:async fn [] nil) 10)
  (swap! !a assoc :handler (^:async fn [] nil))
  (swap! !a assoc :writer write!+)
  [(update m :handlers conj (^:async fn [] nil))
   (.then (js/Promise.resolve 1) (^:async fn [x] x))
   (.then (js/Promise.resolve 1) write!+)
   (reduce (^:async fn [acc x] (let [a (await acc)] (+ a x))) 0 xs)
   (reduce (fn [p x] (.then p #(+ % x))) (js/Promise.resolve 0) xs)
   (reduce (fn [p x] (-> p (.then (fn [_] (write!+ x))))) (js/Promise.resolve nil) xs)
   (reduce (fn [p x] (-> p (.then (fn [_] (write!+ x))) (.catch (fn [_] nil)))) (js/Promise.resolve nil) xs)
   (.reduce arr (^:async fn [acc x] (+ (await acc) x)) 0)])

(defn plain-fns [!a xs]
  (swap! !a (fn [s] (assoc s :k 1)))
  (swap! !a update :count inc)
  [(sort-by :k xs)
   (reduce + 0 xs)]
  (comment (swap! !a (^:async fn [s] s)))
  :done)

(defn async-fn-bound-first [xs]
  (let [f (^:async fn [x] x)]
    (run! f xs)))
