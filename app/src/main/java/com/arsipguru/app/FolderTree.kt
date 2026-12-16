package com.arsipguru.app

/** Fungsi bantu untuk struktur pohon folder. */

fun childrenOf(folders: List<Folder>, parent: Long?): List<Folder> =
    folders.filter { it.parentId == parent }

/** Jalur dari folder utama sampai folder [id] (kosong jika id tidak ada / -1). */
fun pathOf(folders: List<Folder>, id: Long): List<Folder> {
    val byId = folders.associateBy { it.id }
    val out = ArrayList<Folder>()
    var cur: Folder? = byId[id]
    while (cur != null) {
        out.add(0, cur)
        cur = cur.parentId?.let { byId[it] }
    }
    return out
}

/** Id folder ini beserta seluruh keturunannya. */
fun subtreeIds(folders: List<Folder>, id: Long): Set<Long> {
    val out = HashSet<Long>()
    fun walk(x: Long) {
        out.add(x)
        folders.filter { it.parentId == x }.forEach { walk(it.id) }
    }
    walk(id)
    return out
}

/**
 * Folder yang saat ini terkunci: dirinya atau salah satu induknya terkunci
 * dan belum dibuka pada sesi ini.
 */
fun effectiveLocked(folders: List<Folder>, unlocked: Set<Long>): Set<Long> {
    val byId = folders.associateBy { it.id }
    val memo = HashMap<Long, Boolean>()
    fun check(f: Folder): Boolean {
        memo[f.id]?.let { return it }
        val self = f.locked && f.id !in unlocked
        val parent = f.parentId?.let { byId[it] }
        val res = self || (parent != null && check(parent))
        memo[f.id] = res
        return res
    }
    return folders.filter { check(it) }.map { it.id }.toSet()
}

/** Jumlah dokumen per folder, termasuk isi subfolder. */
fun docCounts(folders: List<Folder>, docs: List<Doc>): Map<Long, Int> {
    val byId = folders.associateBy { it.id }
    val m = HashMap<Long, Int>()
    docs.forEach { d ->
        var cur: Folder? = byId[d.folderId]
        while (cur != null) {
            m[cur.id] = (m[cur.id] ?: 0) + 1
            cur = cur.parentId?.let { byId[it] }
        }
    }
    return m
}

/** Daftar datar folder (urut pohon) beserta kedalamannya, tanpa folder yang terkunci. */
fun flatTree(folders: List<Folder>, locked: Set<Long>): List<Pair<Folder, Int>> {
    val out = ArrayList<Pair<Folder, Int>>()
    fun walk(parent: Long?, depth: Int) {
        folders.filter { it.parentId == parent }.forEach { f ->
            if (f.id !in locked) {
                out.add(f to depth)
                walk(f.id, depth + 1)
            }
        }
    }
    walk(null, 0)
    return out
}
