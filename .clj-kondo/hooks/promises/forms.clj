(ns hooks.promises.forms
  "How forms are shaped, and where their values go: threading, fn arities, tails, and the walk of the forms that run in a fn."
  (:require [clj-kondo.hooks-api :as api]))

;; Nodes

(defn tag
  "Returns the tag of `node`, or nil when there is no node."
  [node]
  (some-> node api/tag))

(defn token-sym
  "Returns the symbol in the token `node`, or nil."
  [node]
  (when (api/token-node? node)
    (let [s (api/sexpr node)]
      (when (symbol? s) s))))

(defn head-sym
  "Returns the symbol at the head of the list `node`, or nil."
  [node]
  (when (= :list (tag node))
    (some-> node :children first token-sym)))

(defn meta-flag?
  "Returns true when the metadata of `node` holds `k`, as `^k` or `^{k true}`."
  [k node]
  (boolean (some (fn [m]
                   (let [v (api/sexpr m)]
                     (or (= k v)
                         (and (map? v) (get v k)))))
                 (:meta node))))

(defn async-fn?
  "Returns true when the `defn`, `defn-` or `fn` `node` compiles as async: `:async` on the `fn` symbol or on the name."
  [node]
  (let [[head fname] (:children node)]
    (or (meta-flag? :async head)
        (boolean (and (token-sym fname)
                      (meta-flag? :async fname))))))

(defn fn-literal?
  "Returns true when `node` is a `fn` form or a `#()`."
  [node]
  (or (= :fn (tag node))
      (contains? '#{fn fn*} (head-sym node))))

(defn fn-arities
  "Returns `[params body]` for each arity of the `defn`, `defn-` or `fn` `node`, or of a `letfn` fn."
  [node]
  (let [sig (drop-while #(not (contains? #{:vector :list} (tag %)))
                        (rest (:children node)))]
    (if (= :vector (tag (first sig)))
      [[(first sig) (rest sig)]]
      (for [arity sig
            :when (= :list (tag arity))]
        [(first (:children arity)) (rest (:children arity))]))))

(defn- fn-literal-body
  "Returns the body of the `#()` `node` as a call."
  [node]
  (with-meta (api/list-node (:children node)) (meta node)))

(defn arg
  "Returns the argument at `index` of the call `node`, or nil."
  [node index]
  (nth (rest (:children node)) index nil))

;; Threading

(def ^:private threading
  "The threading forms, and whether each threads into the last argument."
  '{-> false, some-> false, ->> true, some->> true})

(defn- thread-step
  "Returns the call `step` makes with `x` threaded in."
  [x step last?]
  (let [[f & args] (if (= :list (tag step)) (:children step) [step])]
    (with-meta (api/list-node (if last?
                                (concat [f] args [x])
                                (list* f x args)))
      (meta step))))

(defn expand
  "Returns the threading form `node` as the calls it makes, or else `node`."
  [node]
  (let [sym (head-sym node)
        [_ x & steps] (:children node)]
    (if (and (contains? threading sym) x)
      (with-meta (reduce #(thread-step %1 %2 (threading sym)) x steps)
        (meta node))
      node)))

;; Roles

(defn- roles-from
  "Returns a fn that gives the role of each child of a form: `:value` before `start`, then `(role-at index child-count)`."
  [start role-at]
  (fn [children]
    (let [n (count children)]
      (map-indexed (fn [i _] (if (< i start) :value (role-at i n)))
                   children))))

(defn- body-role
  "Returns `:tail` for the last form of a body, and `:statement` for the others."
  [i n]
  (if (= i (dec n)) :tail :statement))

(defn- case-default?
  "Returns true when the child at `i` of a `case` with `n` children is its default."
  [i n]
  (and (odd? n) (= i (dec n))))

(defn- case-role
  "Returns `:tail` for the expressions of a `case`, its default included."
  [i n]
  (if (or (odd? i) (case-default? i n)) :tail :value))

(defn- clause?
  "Returns true when `node` is a `catch` or `finally` clause."
  [node]
  (contains? '#{catch finally} (head-sym node)))

(defn- try-roles
  "Returns the role of each child of a `try`."
  [children]
  (let [last-body (count (remove clause? (rest children)))]
    (map-indexed (fn [i child]
                   (cond (= 'catch (head-sym child)) :tail
                         (or (zero? i) (clause? child)) :value
                         (= i last-body) :tail
                         :else :statement))
                 children)))

(defn- letfn-roles
  "Returns the role of each child of a `letfn`: `:fns` for its fns, then its body's roles."
  [children]
  (assoc (vec ((roles-from 2 body-role) children)) 1 :fns))

(defn- last-role
  "Returns `:tail` for the last child of a form, and `:value` for the others."
  [i n]
  (if (= i (dec n)) :tail :value))

(def ^:private form-roles
  "How forms use their children. A `:tail` child's value is the form's value, a `:statement` child's value is discarded, and a `:value` is used."
  (merge
   (zipmap '[let let* loop loop* binding with-redefs with-open
             when when-not when-let when-some when-first sci/binding sci/with-bindings]
           (repeat (roles-from 2 body-role)))
   (zipmap '[if if-not if-let if-some] (repeat (roles-from 2 (constantly :tail))))
   (zipmap '[doseq dotimes while doto] (repeat (roles-from 2 (constantly :statement))))
   (zipmap '[doall dorun vec] (repeat (roles-from 1 (constantly :tail))))
   (zipmap '[and or] (repeat (roles-from 1 last-role)))
   {'do (roles-from 1 body-role)
    'letfn letfn-roles
    'catch (roles-from 3 body-role)
    'finally (roles-from 1 (constantly :statement))
    'cond (roles-from 1 (fn [i _] (if (even? i) :tail :value)))
    'case (roles-from 2 case-role)
    'try try-roles}))

(defn- child-roles
  "Returns the role of each child of `node`."
  [node]
  (let [children (:children node)]
    (if-let [roles (form-roles (head-sym node))]
      (roles children)
      (repeat (count children) :value))))

;; Tails

(defn- tails
  "Returns the forms whose values become the value of `node`."
  [node]
  (let [node (expand node)
        tail-children (keep (fn [[child role]] (when (= :tail role) child))
                            (map vector (:children node) (child-roles node)))]
    (if (seq tail-children)
      (mapcat tails tail-children)
      [node])))

(defn fn-tails
  "Returns the tails of the fn `node`, a `defn`, `defn-`, `fn` or `#()`."
  [node]
  (if (= :fn (tag node))
    (tails (fn-literal-body node))
    (mapcat (fn [[_ body]] (some-> (last body) tails))
            (fn-arities node))))

;; The walk

(defn- passed-to-tail
  "Returns `flag` for a `:tail` child, whose value becomes its form's value, and false for other children."
  [role flag]
  (and (= :tail role) (boolean flag)))

(defn- child-ctx
  "Returns the context of the child at `index` of a form headed by `sym`, from the form's context and the child's `role`."
  [{:form/keys [statement? awaited?] :as ctx} sym index role]
  (-> ctx
      (assoc :form/statement? (or (= :statement role) (passed-to-tail role statement?))
             :form/awaited? (or (= 'await sym) (passed-to-tail role awaited?)))
      (update :form/path conj [sym index])))

(defn- skipped?
  "Returns true for forms that don't run with the fn: nested fns, `comment` forms and quoted forms."
  [node]
  (or (contains? #{:quote :syntax-quote} (tag node))
      (contains? '#{fn fn* defn defn- comment} (head-sym node))))

(declare walk-fn)

(defn- walk
  "Returns `node` and the forms under it that run with the fn, each paired with its context. A `#()` and the fns of a `letfn` are walked as plain fns of their own."
  [ctx node]
  (cond
    (skipped? node) nil
    (= :fn (tag node)) (walk {:form/async-fn? false} (fn-literal-body node))
    :else (let [node (expand node)
                sym (head-sym node)]
            (cons [node ctx]
                  (mapcat (fn [index child role]
                            (if (= :fns role)
                              (mapcat walk-fn (:children child))
                              (walk (child-ctx ctx sym index role) child)))
                          (range) (:children node) (child-roles node))))))

(defn walk-body
  "Returns the forms that run in a fn `body`, each paired with its context, starting from `ctx`. A context holds `:form/async-fn?`, whether the fn is `^:async`, `:form/statement?`, whether the form's value is discarded, `:form/awaited?`, whether `await` waits for the form's value, and `:form/path`, the head symbol and child index of each form around it, innermost first."
  [ctx body]
  (mapcat (fn [index form role]
            (walk (child-ctx ctx nil index role) form))
          (range) body ((roles-from 0 body-role) body)))

(defn walk-fn
  "Returns the forms that run in the `defn`, `defn-` or `fn` `node`, or in a `letfn` fn, each paired with its context, as `walk-body` does."
  [node]
  (let [ctx {:form/async-fn? (async-fn? node)}]
    (mapcat (fn [[_ body]] (walk-body ctx body))
            (fn-arities node))))
