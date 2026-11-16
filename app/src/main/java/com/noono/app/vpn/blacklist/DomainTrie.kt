package com.noono.app.vpn.blacklist

/**
 * Trie-структура для доменных правил с поддержкой wildcard «*.example.com».
 *
 * Почему Trie:
 *  - lookup O(длина домена), а не O(размер блэклиста).
 *  - wildcard-правила (*.example.com) автоматически покрывают поддомены
 *    без перебора списка.
 *
 * Домен внутри хранится «перевёрнутым»: example.com → [com, example].
 * Это позволяет идти от листа доменного дерева к корню — wildcard *.example.com
 * становится правилом на узле «example», и любой поддомен (a.b.example.com →
 * [com, example, b, a]) проходит через этот узел при обходе.
 *
 * Структура узла:
 *   label: имя DNS-метки (например, «example»)
 *   isWildcardRule: true, если в этом узле лежит «*.parent_of_this»,
 *                   т.е. parent_of_this сам блокируется как wildcard.
 *   children: дочерние узлы (по одной DNS-метке).
 *
 * Потокобезопасность: Trie используется только из VPN-сервиса (одно соединение),
 * но для безопасности доступ к ней идёт через @Volatile снепшот.
 * При обновлении блэклиста создаём новый экземпляр и атомарно переприсваиваем.
 */
class DomainTrie {

    private val root = TrieNode(label = "")

    /**
     * Вставить wildcard-правило «*.example.com».
     * Внутри: создаём/находим узел «com», внутри него — узел «example»,
     * у которого isWildcardRule = true. Точное правило (без *) кладётся
     * как isExactRule в узел «example».
     */
    fun insertWildcard(domain: String) {
        val labels = normalizeLabels(domain) ?: return
        // для *.example.com вставляем все метки КРОМЕ первой звезды
        var node = root
        for (label in labels) {
            node = node.children.getOrPut(label) { TrieNode(label) }
        }
        node.isWildcardRule = true
    }

    /** Вставить точное правило «example.com». */
    fun insertExact(domain: String) {
        val labels = normalizeLabels(domain) ?: return
        var node = root
        for (label in labels) {
            node = node.children.getOrPut(label) { TrieNode(label) }
        }
        node.isExactRule = true
    }

    /**
     * Проверить, попадает ли домен под wildcard-правило.
     *
     * Пример: trie содержит «*.example.com».
     *  - checkWildcard("a.example.com") → true (узел «example», isWildcardRule=true)
     *  - checkWildcard("example.com")   → true (тот же узел)
     *  - checkWildcard("b.a.example.com") → true (прошли через узел «example»)
     *  - checkWildcard("notexample.com") → false
     */
    fun checkWildcard(domain: String): Boolean {
        val labels = normalizeLabels(domain) ?: return false
        // Проходим по всем узлам от листа к корню.
        // Первое же совпадение по wildcard — победа.
        var node = root
        for ((idx, label) in labels.withIndex()) {
            val child = node.children[label] ?: return false
            // Если в этом узле есть wildcard-правило, значит всё, что
            // НАД ним (т.е. родители), было «*.child.parent...» — а нам
            // нужно проверить, что мы УЖЕ прошли нужную глубину (idx > 0).
            if (child.isWildcardRule && idx > 0) return true
            node = child
        }
        // Дошли до листа без срабатывания wildcard.
        return false
    }

    /** Проверить точное совпадение. */
    fun checkExact(domain: String): Boolean {
        val labels = normalizeLabels(domain) ?: return false
        var node = root
        for (label in labels) {
            val child = node.children[label] ?: return false
            node = child
        }
        return node.isExactRule
    }

    /** Полная очистка (используется при перезагрузке блэклиста). */
    fun clear() {
        root.children.clear()
        root.isExactRule = false
        root.isWildcardRule = false
    }

    /**
     * Количество загруженных ПРАВИЛ (узлов, помеченных isExactRule/isWildcardRule).
     * Промежуточные узлы и корень не считаются — метрика для QA/телеметрии
     * («сколько правил реально активно»).
     */
    fun size(): Int {
        var count = 0
        val stack = ArrayDeque<TrieNode>().also { it.add(root) }
        while (stack.isNotEmpty()) {
            val n = stack.removeLast()
            if (n.isExactRule || n.isWildcardRule) count++
            for (c in n.children.values) stack.add(c)
        }
        return count
    }

    /**
     * Разбирает домен на список меток в обратном порядке: «a.b.example.com» →
     * [com, example, b, a]. Возвращает null для пустого/некорректного ввода.
     */
    private fun normalizeLabels(domain: String): List<String>? {
        val cleaned = domain.trim().lowercase().trimEnd('.')
        if (cleaned.isEmpty()) return null
        val parts = cleaned.split('.').filter { it.isNotBlank() }
        if (parts.isEmpty()) return null
        // Wildcard вида «*.example.com» вставляется уже без звёздочки — здесь
        // мы отбрасываем ведущую звезду, если она есть.
        if (parts.first() == "*") {
            return parts.drop(1).reversed()
        }
        return parts.reversed()
    }

    private class TrieNode(
        val label: String,
        var isExactRule: Boolean = false,
        var isWildcardRule: Boolean = false,
        val children: MutableMap<String, TrieNode> = HashMap(),
    )
}
