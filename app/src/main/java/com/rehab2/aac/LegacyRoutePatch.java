package com.rehab2.aac;

import org.json.JSONArray;
import org.json.JSONObject;
import org.json.JSONTokener;
import java.nio.ByteBuffer;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;

/** Prepare-only migration. No filesystem writes or startup activation.
 * Retains unknown JSON fields and all original bytes for a conditional rollback.
 * The committing adapter must back up and revalidate the complete profile/settings snapshot.
 */
public final class LegacyRoutePatch {
    private LegacyRoutePatch() {}
    private static final int MAX_BYTES = 16 * 1024 * 1024;
    public static final class Prepared {
        public final String patientId, snapshotHash, beforeHash, afterHash;
        private final byte[] before, after;
        private Prepared(String patient, String snapshot, byte[] original, byte[] changed) {
            patientId=patient; snapshotHash=snapshot; before=original.clone(); after=changed.clone();
            beforeHash=sha(before); afterHash=sha(after);
        }
        public byte[] backupBytes() { return before.clone(); }
        public byte[] replacement(String patient, String snapshot, byte[] current, byte[] verifiedBackup) {
            requireContext(patient, snapshot);
            if (!beforeHash.equals(sha(current))) throw new IllegalStateException("CATALOG_CHANGED");
            if (!Arrays.equals(before, verifiedBackup)) throw new IllegalStateException("BACKUP_MISMATCH");
            return after.clone();
        }
        public byte[] rollback(String patient, byte[] current) {
            if (!patientId.equals(patient)) throw new IllegalStateException("PROFILE_CHANGED");
            if (!afterHash.equals(sha(current))) throw new IllegalStateException("ROLLBACK_CONFLICT");
            return before.clone();
        }
        private void requireContext(String patient,String snapshot) {
            if (!patientId.equals(patient)) throw new IllegalStateException("PROFILE_CHANGED");
            if (!snapshotHash.equals(snapshot)) throw new IllegalStateException("SNAPSHOT_CHANGED");
        }
    }
    public static Prepared prepare(String patientId, String snapshotHash, byte[] original,
                                   String reviewedCatalogHash, LegacyRoutePlan.Result plan) throws Exception {
        if (patientId == null || !patientId.matches("[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}"))
            throw new IllegalArgumentException("PROFILE_ID");
        if (snapshotHash == null || !snapshotHash.matches("[0-9a-f]{64}"))
            throw new IllegalArgumentException("SNAPSHOT_HASH");
        if (original.length == 0 || original.length > MAX_BYTES) throw new IllegalArgumentException("SIZE_LIMIT");
        if (!sha(original).equals(reviewedCatalogHash)) throw new IllegalStateException("CATALOG_CHANGED");
        if (!plan.conflicts.isEmpty() || !plan.unresolved.isEmpty()) throw new IllegalStateException("UNRESOLVED_REVIEW");
        String text = StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(original)).toString().trim();
        if (text.startsWith("\ufeff")) text=text.substring(1).trim();
        JSONTokener tokener=new JSONTokener(text);
        Object root=tokener.nextValue();
        if (tokener.nextClean()!=0) throw new IllegalArgumentException("TRAILING_DATA");
        JSONArray rows;
        if (root instanceof JSONArray) rows=(JSONArray)root;
        else if (root instanceof JSONObject) rows=((JSONObject)root).getJSONArray("items");
        else throw new IllegalArgumentException("CATALOG_WRAPPER");
        if (rows.length() > 10000) throw new IllegalArgumentException("CATALOG_LIMIT");
        Map<String,JSONObject> byId = new LinkedHashMap<>();
        for (int i=0;i<rows.length();i++) {
            JSONObject row=rows.getJSONObject(i); String id=row.getString("id");
            if (id.trim().isEmpty() || byId.put(id,row)!=null) throw new IllegalArgumentException("DUPLICATE_OR_EMPTY_ID");
        }
        // Independently check stored child/visibility links; do not trust a stale in-memory plan.
        Map<String,Set<String>> graph=new HashMap<>();
        for (String id:byId.keySet()) graph.put(id,new HashSet<>());
        for (Map.Entry<String,JSONObject> entry:byId.entrySet()) {
            JSONObject row=entry.getValue();
            JSONArray children=row.optJSONArray("children");
            if (children!=null) for(int i=0;i<children.length();i++) graph.get(entry.getKey()).add(children.getString(i));
            JSONArray parents=row.optJSONArray("visibleUnderIds");
            if (parents!=null) for(int i=0;i<parents.length();i++) {
                Set<String> links=graph.get(parents.getString(i)); if(links!=null) links.add(entry.getKey());
            }
        }
        for (LegacyRoutePlan.Edge edge:plan.additions) {
            JSONObject parent=byId.get(edge.parent), child=byId.get(edge.child);
            if (parent==null || child==null) throw new IllegalStateException("STORED_NODE_MISSING");
            if (reaches(graph,edge.child,edge.parent)) throw new IllegalStateException("STORED_CYCLE");
            for (JSONObject row:Arrays.asList(parent, child)) {
                if (row.optBoolean("locked") || row.optBoolean("userEdited") || row.optBoolean("translationManualOverride") || row.optBoolean("protectedPlacement"))
                    throw new IllegalStateException("PERSONAL_CHOICE");
                if (row.optBoolean("hidden") || !row.optBoolean("activeForPatient",true))
                    throw new IllegalStateException("HIDDEN_OR_INACTIVE");
            }
            JSONArray children=parent.has("children") ? parent.getJSONArray("children") : new JSONArray();
            boolean present=false;
            for (int i=0;i<children.length();i++) if (edge.child.equals(children.getString(i))) present=true;
            if (!present) children.put(edge.child);
            parent.put("children",children);
            parent.put("opensSubicons",true);
            graph.get(edge.parent).add(edge.child);
        }
        byte[] changed=plan.additions.isEmpty() ? original.clone() : root.toString().getBytes(StandardCharsets.UTF_8);
        if (changed.length>MAX_BYTES) throw new IllegalArgumentException("SIZE_LIMIT");
        return new Prepared(patientId,snapshotHash,original,changed);
    }
    private static boolean reaches(Map<String,Set<String>> graph,String start,String target) {
        Set<String> seen=new HashSet<>();ArrayDeque<String> pending=new ArrayDeque<>();pending.add(start);
        while(!pending.isEmpty()) { String id=pending.removeFirst(); if(id.equals(target))return true;
            if(seen.add(id))pending.addAll(graph.getOrDefault(id,Collections.emptySet())); }
        return false;
    }
    public static String sha(byte[] data) {
        try {
            byte[] digest=MessageDigest.getInstance("SHA-256").digest(data);
            StringBuilder result=new StringBuilder();
            for(byte b:digest) result.append(String.format(Locale.ROOT,"%02x",b&255));
            return result.toString();
        } catch (java.security.NoSuchAlgorithmException e) { throw new IllegalStateException(e); }
    }
}
