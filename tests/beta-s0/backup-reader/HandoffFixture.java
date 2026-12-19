package com.novarehab.s0backup;
import java.io.*;
import java.util.Arrays;
import java.nio.file.*;
import com.rehab2.data.PatientArchive;

/** Disposable, synthetic Windows/JVM bridge. No Android connection or credentials. */
public final class HandoffFixture {
    public static void main(String[] args) throws Exception {
        File root=new File(args[0]);
        String test=args[3];
        if(test.equals("restore")){
            char[] password=new char[64];
            try {
                for(int i=0;i<64;i++){
                    int ch=System.in.read();
                    if(ch<0||ch>127)throw new IOException();
                    password[i]=(char)ch;
                }
                if(System.in.read()!=-1)throw new IOException();
                File target=new File(root,"restore");
                PatientArchive.Result r=PatientArchive.restore(new File(root,"device.rhb"),target,password);
                if(r.files!=3||!PatientArchive.fingerprint(new File(root,"source")).equals(
                   PatientArchive.fingerprint(new File(target,"tree"))))throw new IOException();
            } finally {Arrays.fill(password,'\0');}
            return;
        }
        if(test.equals("hang"))Thread.sleep(15000);
        if(!test.equals("forged")){
            char[] key=RecoveryHandoff.receive(root,args[1],args[2],test.equals("truncated")?500:12000,challenge->{
                System.out.println("INSTRUMENTATION_STATUS: handoff="+challenge);
                if(test.equals("duplicate"))System.out.println("INSTRUMENTATION_STATUS: handoff="+challenge);
                System.out.flush();
            });
            try {
                if(test.equals("ok")){
                    Path source=Files.createDirectory(root.toPath().resolve("source"));
                    Files.write(Files.createDirectory(source.resolve("private")).resolve("settings.json"),
                        "{\"language\":\"uk\",\"test\":\"Čšž Тест\"}".getBytes("UTF-8"));
                    Path external=Files.createDirectory(source.resolve("external-0"));
                    Files.write(external.resolve("sample.dat"),new byte[530000]);
                    Files.write(external.resolve("order.json"),"[1,2,3]".getBytes("UTF-8"));
                    PatientArchive.create(source.toFile(),new File(root,"device.rhb"),key);
                }
            } finally {Arrays.fill(key,'\0');}
        }
        if(test.equals("disconnect"))System.exit(1);
        System.out.println("INSTRUMENTATION_RESULT: status=VERIFIED_ENCRYPTED_BACKUP");
        System.out.println("INSTRUMENTATION_RESULT: file=1ab1234f-37d1-457a-b94f-3795ed74b099.rhb");
        System.out.println("INSTRUMENTATION_RESULT: files=12");
        System.out.println("INSTRUMENTATION_RESULT: bytes=420");
        System.out.println("INSTRUMENTATION_RESULT: sourceVersionCode=11280");
        System.out.println("INSTRUMENTATION_RESULT: sha256="+args[1]);
        if(test.equals("tampered-result"))System.out.println("INSTRUMENTATION_RESULT: status=FAILED");
        if(!test.equals("missing-end"))System.out.println("INSTRUMENTATION_CODE: -1");
        if(test.equals("extra"))System.out.println("INSTRUMENTATION_RESULT: status=FAILED");
    }
}
