package dev.uem.em.core

/**
 * A list whose first item has the number [base]. For a small world of its own (a rebuilt amateur season, see mgmt.AmateurBooks) whose
 * players, clubs and matches have numbers no list of the career reaches: a number alone says which of the two it belongs to. The size
 * counts from 0 like any list's, so code that gives the next item the number `list.size` goes on from [base]; walking through the list
 * gives its own items only, and a number below [base] finds nothing.
 */
class NumberedFrom<T>(val base: Int) : AbstractMutableList<T>() {
    /** The items, the one with the number [base] first. */
    val own = ArrayList<T>()

    override val size: Int get() = base + own.size
    override fun isEmpty() = own.isEmpty()

    @Suppress("UNCHECKED_CAST")
    override fun get(index: Int): T = own.getOrNull(index - base) as T
    override fun set(index: Int, element: T): T = own.set(index - base, element)
    override fun add(element: T): Boolean = own.add(element)
    override fun add(index: Int, element: T) = own.add(index - base, element)
    override fun removeAt(index: Int): T = own.removeAt(index - base)
    override fun clear() = own.clear()

    override fun iterator(): MutableIterator<T> = own.iterator()
    override fun listIterator(): MutableListIterator<T> = listIterator(base)
    override fun listIterator(index: Int): MutableListIterator<T> = Walk(own.listIterator((index - base).coerceIn(0, own.size)))

    /** The list's own items with their numbers. */
    private inner class Walk(private val it: MutableListIterator<T>) : MutableListIterator<T> by it {
        override fun nextIndex() = base + it.nextIndex()
        override fun previousIndex() = base + it.previousIndex()
    }

    // (Copies are made of the own items: the inherited ones would make room for [size] of them first.)
    @Suppress("NOTHING_TO_OVERRIDE")
    override fun toArray(): Array<Any?> = own.toTypedArray<Any?>()
}
