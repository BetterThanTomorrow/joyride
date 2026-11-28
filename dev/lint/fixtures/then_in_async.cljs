(ns fixtures.then-in-async
  "Lines ending in `; R` get a `:joyride/then-in-async` finding."
  {:clj-kondo/config '{:linters {:misplaced-async-metadata {:level :off}
                                 :joyride/then-in-async {:level :warning}}}})

(defn read+ [x] (js/Promise.resolve x))

(defn cleanup [] nil)

;; Reported

(defn ^:async then-returned+ [] (.then (read+ 1) inc)) ; R

(defn ^:async then-awaited+ [] (await (.then (read+ 1) inc))) ; R

(defn ^:async then-bound+ [] (let [x (await (.then (read+ 1) inc))] x)) ; R

(defn ^:async then-statement+ [] (.then (read+ 1) inc) :done) ; R

(defn ^:async then-threaded+ [] (await (-> (read+ 1) (.then inc)))) ; R

(defn ^:async catch-awaited+ [] (await (.catch (read+ 1) (fn [_] :fallback)))) ; R

(defn ^:async catch-bound+ [] (let [x (.catch (read+ 1) (constantly nil))] (await x))) ; R

(defn ^:async catch-returned+ [] (.catch (read+ 1) (constantly nil))) ; R

(defn ^:async finally-awaited+ [] (await (.finally (read+ 1) cleanup))) ; R

(defn ^:async finally-statement+ [] (.finally (read+ 1) cleanup) :done) ; R

(defn ^:async multi-arity+
  ([] (await (multi-arity+ 1)))
  ([x] (await (.then (read+ 1) #(+ x %))))) ; R

(defn ^:async in-try+ [] (try (await (.then (read+ 1) inc)) (catch :default _ nil))) ; R

(defn ^:async in-doseq+ [] (doseq [_ [1 2]] (await (.then (read+ 1) inc)))) ; R

(defn anonymous-async-fns []
  [(^:async fn [] (.then (read+ 1) inc)) ; R
   (fn ^:async named [] (.then (read+ 1) inc))]) ; R

;; Not reported

(defn ^:async awaited+ [] (inc (await (read+ 1))))

(defn ^:async in-combinator+ [] (await (js/Promise.all [(.then (read+ 1) inc) (.then (read+ 2) inc)])))

(defn ^:async started-with-catch+ []
  (.catch (read+ 1) (fn [e] (js/console.error e)))
  (.catch (.then (read+ 1) inc) (fn [e] (js/console.error e)))
  (-> (read+ 1) (.then inc) (.catch (fn [e] (js/console.error e))))
  (when true
    (.catch (read+ 1) (fn [e] (js/console.error e))))
  :done)

(defn ^:async in-plain-fn+ [] (let [g (fn [] (.then (read+ 1) inc))] (await (g))))

(defn ^:async try-catch-finally+ [] (try (await (read+ 1)) (catch :default _ :fallback) (finally (cleanup))))

(defn plain+ [] (.then (read+ 1) inc))

(defn ^:async in-comment+ [] (comment (.then (read+ 1) inc)) (await (read+ 1)))

(defn misplaced-async-meta []
  [(fn ^:async [] (.then (read+ 1) inc))
   ^:async (fn [] (.then (read+ 1) inc))])
