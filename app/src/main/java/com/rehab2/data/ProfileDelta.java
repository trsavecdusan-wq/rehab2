package com.rehab2.data;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import javax.crypto.SecretKey;

/** Wire format v1. The authenticated patient is the shared patient ID, never the
 * local profile alias or the call contact. No credentials are serialized here. */
public final class ProfileDelta {
    private static final Set<String> KINDS=new HashSet<>(Arrays.asList(
        "layout","contentManifest","imageChunk","speechChunk","translation","contact",
        "callHistory","profile","learning","statistics","progress","aiMemory",
        "proposal","favorite","reporting","language","reportLocale","plan","lessonReset"));
    public final String patient,kind,id,eventId;
    public final long expected;
    public final boolean deleted;
    public ProfileDelta(String patient,String kind,String id,String eventId,long expected,boolean deleted) {
        if(!KINDS.contains(kind)||expected<0||expected>=9007199254740991L || (deleted&&expected==0))
            throw new IllegalArgumentException("Invalid change");
        for(String key:Arrays.asList(patient,id,eventId))
            if(key==null || !key.matches("[a-zA-Z0-9][a-zA-Z0-9_-]{0,95}"))
                throw new IllegalArgumentException("Invalid identifier");
        this.patient=patient;this.kind=kind;this.id=id;this.eventId=eventId;
        this.expected=expected;this.deleted=deleted;
    }
    private byte[] aad(){
        // All strings are restricted to ASCII identifiers, so the tuple has a single encoding.
        return ("[1,\""+patient+"\",\""+kind+"\",\""+id+"\",\""+eventId+"\","+expected+","+deleted+"]")
            .getBytes(StandardCharsets.US_ASCII);
    }
    public byte[] seal(SecretKey key,byte[] content) throws GeneralSecurityException {
        if(content.length<1 || content.length>190*1024)throw new IllegalArgumentException("Invalid content length");
        return ProtectedEnvelope.seal(key,aad(),content);
    }
    public byte[] open(SecretKey key,byte[] sealed) throws GeneralSecurityException {
        if(sealed.length<29 || sealed.length>190*1024+28)throw new IllegalArgumentException("Invalid content length");
        return ProtectedEnvelope.open(key,aad(),sealed);
    }
}
