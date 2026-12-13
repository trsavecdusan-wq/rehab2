package com.rehab2.aac;

import org.json.JSONArray;
import org.json.JSONObject;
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
        String text = new String(original, StandardCharsets.UTF_8).trim();
        if (text.startsWith("\ufeff")) text=text.substring(1).trim();
        Object root;
        JSONArray rows;
        if (text.startsWith("[")) { root=rows=new JSONArray(text); }
        else { JSONObject object=new JSONObject(text); root=object; rows=object.getJSONArray("items"); }
        if (rows.length() > 10000) throw new IllegalArgumentException("CATALOG_LIMIT");
        Map<String,JSONObject> byId = new LinkedHashMap<>();
        for (int i=0;i<rows.length();i++) {
            JSONObject row=rows.getJSONObject(i); String id=row.getString("id");
            if (id.trim().isEmpty() || byId.put(id,row)!=null) throw new IllegalArgumentException("DUPLICATE_OR_EMPTY_ID");
        }
        for (LegacyRoutePlan.Edge edge:plan.additions) {
            JSONObject parent=byId.get(edge.parent), child=byId.get(edge.child);
            if (parent==null || child==null) throw new IllegalStateException("STORED_NODE_MISSING");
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
        }
        byte[] changed=plan.additions.isEmpty() ? original.clone() : root.toString().getBytes(StandardCharsets.UTF_8);
        if (changed.length>MAX_BYTES) throw new IllegalArgumentException("SIZE_LIMIT");
        return new Prepared(patientId,snapshotHash,original,changed);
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
