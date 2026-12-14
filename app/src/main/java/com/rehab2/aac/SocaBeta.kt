package com.rehab2.aac

import android.content.Context
import com.rehab2.content.GraphicStylePolicy
import com.rehab2.content.GraphicStylePolicy.Style
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest

/** Only the explicitly provisioned test profile sees this addendum. The signed
 * index pins both languages, every edge and all usable image digests. Normal
 * document imports remain preview-only. Nothing is written to the AAC tree. */
object SocaBeta {
    const val INDEX = "9ec4f23cee1a1aa4ac59cd0028589bc686bfb842aa72ce4c8b7af6cf8d9ce875"
    private fun digest(bytes: ByteArray) = MessageDigest.getInstance("SHA-256")
        .digest(bytes).joinToString("") { "%02x".format(it) }
    private data class Pack(val owner:String, val directory:File, val nodes:List<JSONObject>,
                            val edges:Map<String,List<String>>) {
        val images = buildMap {
            for (node in nodes) {
                put(node.getString("id"), node)
                node.getString("alias").takeIf { it.isNotBlank() }?.let { put(it,node) }
            }
        }
        fun key(id:String, existing:Set<String>):String {
            val alias=images[id]?.getString("alias")
            return if(!alias.isNullOrEmpty() && alias in existing) alias else id
        }
    }
    @Volatile private var cached:Pack?=null
    private fun pack(c:Context,owner:String):Pack? {
        cached?.takeIf { it.owner==owner }?.let { return it }
        return runCatching {
            val root=c.getExternalFilesDir(null)?.canonicalFile ?: return null
            val dir=File(root,"NovaRehab/ContentPacks/Beta1/"+digest(owner.toByteArray()))
            val index=File(dir,"index.json")
            if(!index.isFile || index.canonicalFile!=index || index.length() !in 1..524288L) return null
            val bytes=index.inputStream().use { input ->
                ByteArray(index.length().toInt()).also { java.io.DataInputStream(input).readFully(it);check(input.read()==-1) }
            }
            check(digest(bytes)==INDEX)
            val doc=JSONObject(String(bytes,Charsets.UTF_8))
            val nodes=doc.getJSONArray("nodes")
            val edges=doc.getJSONObject("edges")
            Pack(owner,dir,(0 until nodes.length()).map(nodes::getJSONObject),
                edges.keys().asSequence().associateWith { key ->
                    val ids=edges.getJSONArray(key)
                    (0 until ids.length()).map(ids::getString)
                }).also { cached=it }
        }.getOrNull()
    }
    fun count(c:Context,owner:String)=pack(c,owner)?.nodes?.count { !it.optBoolean("group") } ?: 0

    /** Reuse the patient's own objects for known meanings. New items have no
     * root positions and are never passed to an editor or migration. */
    fun catalog(c:Context,base:List<AacItem>):List<AacItem> {
        val owner=runCatching { AacPatientImages.store(c).currentPatientId() }.getOrNull() ?: return base
        val pack=pack(c,owner) ?: return base
        val known=base.associateBy { it.id }
        if(pack.nodes.any { it.getString("id") in known }) return base
        val links=pack.edges.map { (id,children) ->
            pack.key(id,known.keys) to children.map { pack.key(it,known.keys) }.distinct()
        }.toMap()
        val additions=pack.nodes.mapNotNull { node ->
            val id=node.getString("id")
            if(pack.key(id,known.keys) in known) return@mapNotNull null
            val labels=mapOf("sl" to node.getString("sl"),"uk" to node.getString("uk"))
            val words=node.getJSONArray("speech")
            val speech=mapOf("sl" to words.getString(0),"uk" to words.getString(1))
            val children=links[id].orEmpty()
            AacItem(id=id,conceptId=id,labelSl=labels.getValue("sl"),labelUk=labels["uk"],
                labelByLanguage=labels,speechTextByLanguage=speech,speechText=speech["sl"],
                speakTextSl=speech["sl"],speakTextUk=speech["uk"],imagePath="",iconSource=IconSource.SOCA,
                actionType="speak",targetPageId="",isRootItem=false,isHiddenUntilParent=true,
                children=children,opensSubicons=children.isNotEmpty(),addsToSentence=false,
                guidedQuestionsEnabled=false,speaksImmediately=!node.optBoolean("group"))
        }
        return base+additions
    }

    /** Append after the normal care, anatomy and drink resolvers, never sort
     * their results. Do not revive disabled records or change custom routes. */
    fun children(c:Context,parent:AacItem,byId:Map<String,AacItem>,original:List<AacItem>):List<AacItem> {
        val pack=cached ?: return original
        if(parent.userEdited || parent.locked || parent.id.startsWith("soca_") ||
            byId["soca_group_health"]==null || pack.owner!=AacPatientImages.store(c).currentPatientId()) return original
        val key=pack.images[parent.id]?.getString("id") ?: parent.id
        val entries=pack.edges[key] ?: return original
        val extra=entries.mapNotNull { byId[pack.key(it,byId.keys)] }.filter { it.activeForPatient && it.id!=parent.id }
        return (original+extra).distinctBy { it.id }
    }

    fun image(c:Context,owner:String,item:AacItem,style:Style):File? {
        val pack=pack(c,owner) ?: return null
        val node=pack.images[item.id] ?: return null
        val virtual=item.id==node.getString("id") && item.iconSource==IconSource.SOCA
        fun verified(hash:String):File? {
            if(hash.isEmpty())return null
            val file=File(pack.directory,"images/$hash.png")
            if(!file.isFile || file.canonicalFile!=file || file.length() !in 1..16777216L)return null
            val sha=MessageDigest.getInstance("SHA-256")
            file.inputStream().use { stream ->
                val buffer=ByteArray(32768)
                var total=0
                while(true) {
                    val n=stream.read(buffer)
                    if(n<0)break
                    total+=n
                    if(total>16777216)return null
                    sha.update(buffer,0,n)
                }
            }
            return file.takeIf { MessageDigest.isEqual(sha.digest(),hash.chunked(2).map { it.toInt(16).toByte() }.toByteArray()) }
        }
        val selection=when(style) {
            Style.SOCA_PHOTO_B -> "realistic"
            Style.SOCA_DRAWN_A -> "illustrated"
            Style.EXISTING -> null
        }
        return selection?.let { verified(node.optString(it)) }
            ?: if(virtual)verified(node.getString("original")) else null
    }
}
