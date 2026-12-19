package com.rehab2.aac

import com.rehab2.data.PlatformAtomicFiles
import com.rehab2.data.RecoverableFileSet
import java.io.File

/** Fixed legacy catalogue/DOM pair. Never accepts document paths from a journal. */
internal object AacHomeTransaction {
    private fun dataDirectory(file:File):File? = when {
        file.name=="aac_items.json" && file.parentFile?.name=="data" -> file.parentFile
        file.name=="dom.json" && file.parentFile?.name=="profiles" && file.parentFile?.parentFile?.name=="data" -> file.parentFile?.parentFile
        else -> null
    }
    private fun transaction(dir:File)=RecoverableFileSet(File(dir,".home-transaction-v1.bin"),mapOf(
        "items" to AacDocumentStore.rawStore(File(dir,"aac_items.json")),
        "dom" to AacDocumentStore.rawStore(File(dir,"profiles/dom.json"),false)
    ),{a,b->PlatformAtomicFiles.replace(a,b)})
    fun recover(file:File) {dataDirectory(file)?.let{transaction(it).recover()}}
    fun commit(items:File,dom:File,beforeItems:ByteArray?,beforeDom:ByteArray?,afterItems:ByteArray,afterDom:ByteArray) {
        val dir=requireNotNull(dataDirectory(items))
        require(items.canonicalFile==File(dir,"aac_items.json").canonicalFile)
        require(dom.canonicalFile==File(dir,"profiles/dom.json").canonicalFile)
        transaction(dir).commit(mapOf("items" to beforeItems,"dom" to beforeDom),mapOf("items" to afterItems,"dom" to afterDom))
    }
}
