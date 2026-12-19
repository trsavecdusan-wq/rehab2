package com.rehab2.aac

/** Structural catalogue audit, including later pages and shared children. Not a UI visibility claim. */
object AacCatalogGraph {
    fun storedChildren(parent: AacItem, catalogue: Collection<AacItem>): List<AacItem> {
        val byId = catalogue.associateBy { it.id }
        return (parent.children.mapNotNull(byId::get) + catalogue
            .filter { parent.id in it.visibleUnderIds && it.id !in parent.children }
            .sortedBy { it.priority }).distinctBy { it.id }
    }

    /** Patient subtrees can be much deeper than the built-in graph. Each ID
     * enters the worklist once, including when a stored branch contains a cycle. */
    fun reaches(links:Map<String,List<String>>,from:String,target:String):Boolean {
        val seen=hashSetOf(from)
        val pending=ArrayDeque<String>()
        pending.add(from)
        while(pending.isNotEmpty()){
            val id=pending.removeLast()
            if(id==target)return true
            links[id].orEmpty().forEach{if(seen.add(it))pending.add(it)}
        }
        return false
    }

    fun reachable(catalogue: Collection<AacItem>): Set<String> {
        val byId = catalogue.associateBy { it.id }
        val pages = catalogue.flatMap { item -> item.placements.map { it.pageId to item.id } }
            .groupBy({ it.first }, { it.second })
        // All configured page placements are browsable, not just page_1.
        val pending = ArrayDeque(catalogue.filter {
            it.fixedTopRowPosition != null || (it.isRootItem && !it.isHiddenUntilParent) || it.placements.isNotEmpty()
        }.map { it.id })
        val found = linkedSetOf<String>()
        while (pending.isNotEmpty()) {
            val id = pending.removeFirst()
            if (!found.add(id)) continue
            val parent = byId[id] ?: continue
            storedChildren(parent, catalogue).forEach { pending.add(it.id) }
            if (parent.actionType == "open_page") pages[parent.targetPageId].orEmpty().forEach(pending::add)
        }
        return found
    }

    /** Approved defaults lead; additional stored/personal routes must not disappear. */
    fun withStoredRoutes(defaults: List<AacItem>, stored: List<AacItem>): List<AacItem> =
        (defaults + stored).distinctBy { it.id }
}
