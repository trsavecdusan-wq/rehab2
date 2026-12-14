package com.rehab2.content;

import com.rehab2.data.RecoverableFileStore;
import java.io.*;
import java.security.MessageDigest;
import java.util.*;
import com.rehab2.content.GraphicStylePolicy.*;

/** Patient-private, image-only overlay. No catalogue, position, label or speech writer.
 * One document atomically holds the selected collection, reviewed bindings and all
 * three override levels. Importing a collection alone never creates this document.
 * The Android caller owns patient identity and verifies reviewed pack entries before
 * saving. This class has no network access and never copies/deletes original artwork.
 */
public final class GraphicStyleStore {
    public interface ReviewVerifier { void verify(String collection, Binding binding) throws Exception; }
    public static final class Binding {
        public final String concept, source, image, illustratedHash, realisticHash;
        public Binding(String concept,String source,String image,String illustratedHash,String realisticHash) {
            id(concept);soca(source);soca(image);hashOrEmpty(illustratedHash);hashOrEmpty(realisticHash);
            if(illustratedHash.isEmpty()&&realisticHash.isEmpty())throw new IllegalArgumentException("No reviewed image");
            this.concept=concept;this.source=source;this.image=image;
            this.illustratedHash=illustratedHash;this.realisticHash=realisticHash;
        }
    }
    public static final class State {
        public final String patient,collection;
        public final boolean enabled;
        public final Preferences preferences;
        public final Map<String,Binding> bindings;
        public State(String patient,String collection,boolean enabled,Preferences preferences,Collection<Binding> bindings) {
            uuid(patient);hashOrEmpty(collection);Objects.requireNonNull(preferences);
            if(enabled&&collection.isEmpty())throw new IllegalArgumentException("Collection required");
            if(bindings.size()>413)throw new IllegalArgumentException("Binding limit");
            Map<String,Binding> copy=new LinkedHashMap<>();
            for(Binding binding:bindings)if(copy.put(binding.concept,binding)!=null)throw new IllegalArgumentException("Duplicate concept");
            if(!copy.isEmpty()&&collection.isEmpty())throw new IllegalArgumentException("Binding collection required");
            this.patient=patient;this.collection=collection;this.enabled=enabled;this.preferences=preferences;
            this.bindings=Collections.unmodifiableMap(copy);
        }
        public static State unchanged(String patient) {return new State(patient,"",false,Preferences.unchanged(),Collections.emptyList());}
    }
    public static final class Snapshot {
        public final State state;
        private final byte[] bytes;
        private Snapshot(State state,byte[] bytes){this.state=state;this.bytes=bytes==null?null:bytes.clone();}
    }
    private final String patient;
    private final RecoverableFileStore storage;
    private final ReviewVerifier verifier;
    public GraphicStyleStore(File file,String patient,RecoverableFileStore.AtomicReplace replace,ReviewVerifier verifier) {
        uuid(patient);this.patient=patient;this.verifier=Objects.requireNonNull(verifier);
        storage=new RecoverableFileStore(file,512*1024,bytes->{State state=decode(bytes);if(!state.patient.equals(patient))throw new IOException("Graphic patient mismatch");},replace);
    }
    public Snapshot read()throws Exception { return read(State.unchanged(patient)); }
    public Snapshot read(State initial)throws Exception {
        if(!initial.patient.equals(patient))throw new IOException("Graphic patient mismatch");
        byte[] bytes=storage.read();return new Snapshot(bytes==null?initial:decode(bytes),bytes);
    }
    public Snapshot save(Snapshot expected,State proposed)throws Exception {
        if(!proposed.patient.equals(patient)||!expected.state.patient.equals(patient))throw new IOException("Graphic patient changed");
        return RecoverableFileStore.atomic(()->{
            // A review is tied to exact source pixels. Unreviewed B cannot inherit A's approval.
            for(Binding binding:proposed.bindings.values())verifier.verify(proposed.collection,binding);
            byte[] next=encode(proposed), before=expected.bytes;
            if(before==null) {
                // First activation also needs a real retained generation: undo must
                // restore the pre-existing images without deleting the imported pack.
                before=encode(expected.state);storage.commit(null,before);
            }
            storage.commit(before,next);return new Snapshot(proposed,next);
        });
    }
    /** Restore a retained generation as another checked commit; retain both collections. */
    public Snapshot restorePrevious(Snapshot expected)throws Exception {
        return RecoverableFileStore.atomic(()->{
            byte[] previous=storage.readPrevious();if(previous==null)throw new IOException("No previous graphic choices");
            return save(expected,decode(previous));
        });
    }
    /** Null means keep the existing valid image. Protected photographs/manual choices
     * never even open the collection. Caller must additionally decode the returned PNG.
     * nearestParents is the actual displayed route, not a guessed semantic category.
     */
    public static File resolve(State state,String concept,List<String> nearestParents,
                               boolean personalPhoto,boolean protectedChoice,File collections)throws Exception {
        if(!state.enabled||personalPhoto||protectedChoice)return null;
        Style style=GraphicStylePolicy.selected(state.preferences,concept,nearestParents);
        if(style==Style.EXISTING)return null;
        Binding binding=state.bindings.get(concept);if(binding==null)return null;
        String hash=style==Style.SOCA_DRAWN_A?binding.illustratedHash:binding.realisticHash;
        if(hash.isEmpty())return null;
        File root=collections.getCanonicalFile(),pack=new File(root,state.collection);
        File folder=new File(pack,style==Style.SOCA_DRAWN_A?"ILLUSTRATED":"REALISTIC"),image=new File(folder,binding.image+".png");
        if(!pack.getCanonicalFile().equals(pack)||!folder.getCanonicalFile().equals(folder)||!image.getCanonicalFile().equals(image))throw new IOException("Graphic linked path");
        if(!image.isFile()||image.length()<=0||image.length()>16L*1024*1024)return null;
        MessageDigest sha=MessageDigest.getInstance("SHA-256");long length=0;
        try(InputStream input=new FileInputStream(image)) {byte[] buffer=new byte[8192];int n;
            while((n=input.read(buffer))!=-1){length+=n;if(length>16L*1024*1024)return null;sha.update(buffer,0,n);}}
        if(length!=image.length()||!hex(sha.digest()).equals(hash))return null;
        return image;
    }
    private static byte[] encode(State state)throws IOException {
        // Binary format avoids ambiguous property separators in valid semantic IDs.
        ByteArrayOutputStream bytes=new ByteArrayOutputStream();DataOutputStream out=new DataOutputStream(bytes);
        out.writeInt(0x52475331);out.writeUTF(state.patient);out.writeUTF(state.collection);out.writeBoolean(state.enabled);
        out.writeUTF(state.preferences.profile.name());styles(out,state.preferences.categories);styles(out,state.preferences.icons);
        out.writeInt(state.bindings.size());
        for(Binding binding:new TreeMap<>(state.bindings).values()) {
            out.writeUTF(binding.concept);out.writeUTF(binding.source);out.writeUTF(binding.image);
            out.writeUTF(binding.illustratedHash);out.writeUTF(binding.realisticHash);
        }
        out.flush();return bytes.toByteArray();
    }
    private static State decode(byte[] bytes)throws IOException {
        try(DataInputStream input=new DataInputStream(new ByteArrayInputStream(bytes))) {
            if(input.readInt()!=0x52475331)throw new IOException("Graphic schema");
            String patient=input.readUTF(),collection=input.readUTF();int flag=input.readUnsignedByte();if(flag>1)throw new IOException("Graphic activation flag");
            Preferences prefs=new Preferences(Style.valueOf(input.readUTF()),styles(input),styles(input));
            int count=input.readInt();if(count<0||count>413)throw new IOException("Graphic binding count");
            List<Binding> bindings=new ArrayList<>();
            for(int i=0;i<count;i++)bindings.add(new Binding(input.readUTF(),input.readUTF(),input.readUTF(),input.readUTF(),input.readUTF()));
            if(input.read()!=-1)throw new IOException("Graphic trailing data");
            return new State(patient,collection,flag==1,prefs,bindings);
        }catch(IllegalArgumentException e){throw new IOException("Invalid graphic document",e);}
    }
    private static void styles(DataOutputStream out,Map<String,Style> values)throws IOException {
        out.writeInt(values.size());for(Map.Entry<String,Style> entry:new TreeMap<>(values).entrySet()){out.writeUTF(entry.getKey());out.writeUTF(entry.getValue().name());}
    }
    private static Map<String,Style> styles(DataInputStream input)throws IOException {
        int count=input.readInt();if(count<0||count>10000)throw new IOException("Graphic override count");
        Map<String,Style> values=new LinkedHashMap<>();
        for(int i=0;i<count;i++){String key=input.readUTF();if(values.put(key,Style.valueOf(input.readUTF()))!=null)throw new IOException("Duplicate graphic override");}
        return values;
    }
    private static void id(String value){if(value==null||!value.matches("[A-Za-z0-9][A-Za-z0-9_.:-]{0,159}"))throw new IllegalArgumentException("Semantic ID");}
    private static void soca(String value){if(value==null||!value.matches("soca_[a-z0-9_]{1,140}"))throw new IllegalArgumentException("Soča ID");}
    private static void uuid(String value){if(value==null||!UUID.fromString(value).toString().equals(value))throw new IllegalArgumentException("Patient UUID");}
    private static void hashOrEmpty(String value){if(value==null||!value.isEmpty()&&!value.matches("[a-f0-9]{64}"))throw new IllegalArgumentException("Graphic SHA-256");}
    private static String hex(byte[] value){StringBuilder s=new StringBuilder();for(byte b:value)s.append(String.format(Locale.ROOT,"%02x",b&255));return s.toString();}
}
