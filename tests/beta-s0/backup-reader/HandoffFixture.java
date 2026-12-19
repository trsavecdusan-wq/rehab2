package com.novarehab.s0backup;
import java.io.*;
import java.util.Arrays;

/** Disposable, synthetic Windows/JVM bridge. No Android connection or credentials. */
public final class HandoffFixture {
    public static void main(String[] args) throws Exception {
        File root=new File(args[0]);
        String test=args[3];
        if(test.equals("hang"))Thread.sleep(15000);
        if(!test.equals("forged")){
            char[] key=RecoveryHandoff.receive(root,args[1],args[2],test.equals("truncated")?500:12000,challenge->{
                System.out.println("INSTRUMENTATION_STATUS: handoff="+challenge);
                if(test.equals("duplicate"))System.out.println("INSTRUMENTATION_STATUS: handoff="+challenge);
                System.out.flush();
            });
            Arrays.fill(key,'\0');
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
