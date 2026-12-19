package com.rehab2.data;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.*;
import java.util.*;
import org.json.*;

public final class CompareProfileArchivesTest {
    static int checks;
    static void ok(boolean b){if(!b)throw new AssertionError(checks);checks++;}
    static final String DIR="external-0/NovaRehab/data";
    static void entry(DataOutputStream out,String name,byte[] file)throws Exception{
        byte[] path=name.getBytes(StandardCharsets.UTF_8);
        out.writeByte(file==null?0:1);out.writeInt(path.length);out.write(path);
        if(file==null)file=new byte[0];
        out.writeLong(file.length);
        out.write(MessageDigest.getInstance("SHA-256").digest(file));
        out.write(file);
    }
    static byte[] snapshot(int variant)throws Exception{
        ByteArrayOutputStream data=new ByteArrayOutputStream();
        try(DataOutputStream out=new DataOutputStream(data)){
            out.writeInt(0x52484131);out.writeInt(variant>=6?9:5);
            entry(out,"external-0",null);entry(out,"external-0/NovaRehab",null);entry(out,DIR,null);
            JSONArray rows=new JSONArray();
            for(int i=1;i<=25;i++){
                var pos=new JSONObject().put("pageId","page_1").put("position5x5",variant==2&&i==25?1:i);
                var row=new JSONObject().put("id","synthetic_"+i).put("labelUk","Вода")
                    .put("placements",new JSONArray().put(pos));
                if(i==1)row.put("children",new JSONArray().put("synthetic_2"));
                if(variant==2 && i==2)row.put("visibleUnderIds",new JSONArray().put("missing").put("missing"))
                    .put("actionType","open_page").put("targetPageId","absent");
                if(variant==5 && i==3)row.put("id","synthetic_1");
                rows.put(row);
            }
            entry(out,DIR+"/aac_items.json",rows.toString().getBytes(StandardCharsets.UTF_8));
            byte[] media=new byte[300000];media[299999]=(byte)variant;
            entry(out,DIR+(variant==3?"/AAC_ITEMS.json":variant==4?"/../bad":"/synthetic_photo.png"),media);
            if(variant>=6){
                var docs=new JSONArray();
                for(String name:List.of("aac_usage_synthetic","aac_language_settings","patient_icon_presentation",
                        variant==8?"aac_language_settings":variant==6?"call_history_synthetic":"aac_fixed_answer_display")){
                    var row=new JSONObject().put("key","sensitive").put("type","string")
                        .put("value",name.startsWith("aac_usage")?"private-value-"+variant:"unchanged");
                    docs.put(new JSONObject().put("name",name).put("entries",new JSONArray().put(row)));
                }
                entry(out,"preferences.json",new JSONObject().put("schema",1).put("documents",docs).toString().getBytes(StandardCharsets.UTF_8));
                entry(out,"clinical.rdb",new byte[]{(byte)variant});
                entry(out,"speech-settings.json",new byte[]{4});
                entry(out,DIR+"/sample.AAC",new byte[]{(byte)variant});
            }
            out.writeInt(0x454e4431);
        }
        return data.toByteArray();
    }
    static CompareProfileArchives.Inventory read(byte[] b)throws Exception{
        return CompareProfileArchives.readItems(new ByteArrayInputStream(b));
    }
    static void reject(byte[] b)throws Exception{
        try{read(b);}catch(IOException ok){checks++;return;}
        throw new AssertionError("invalid input accepted");
    }
    static CompareProfileArchives.Inventory encrypted(byte[] b)throws Exception{
        Path file=Files.createTempFile(Path.of("build"),"synthetic-", ".rhb");
        String testKey=UUID.randomUUID().toString().replace("-","").repeat(2);
        try(OutputStream out=Files.newOutputStream(file)){
            ProtectedEnvelope.exportStream(testKey.toCharArray(),new ByteArrayInputStream(b),out);
        }
        InputStream before=System.in;
        try{
            System.setIn(new ByteArrayInputStream(testKey.getBytes(StandardCharsets.US_ASCII)));
            return CompareProfileArchives.load(file.toString());
        }finally{System.setIn(before);}
    }
    public static void main(String[] args)throws Exception{
        var a=encrypted(snapshot(0));var b=encrypted(snapshot(1));
        ok(a.entries.size()==25 && b.entries.size()==25 && a.files.size()==2);
        ok(a.missingLinks==0 && a.duplicateLinks==0 && a.slotConflicts==0);
        var c=read(snapshot(2));
        ok(c.missingLinks==2 && c.duplicateLinks==1 && c.slotConflicts==1 && c.missingPages==1);
        PrintStream before=System.out;
        ByteArrayOutputStream report=new ByteArrayOutputStream();
        try{
            System.setOut(new PrintStream(report));
            CompareProfileArchives.compare(a,b);
        }finally{System.setOut(before);}
        String summary=report.toString(StandardCharsets.UTF_8);
        ok(summary.contains("filesChanged=1") && summary.contains("identical=25") && summary.contains("activation=false"));
        ok(!summary.contains("synthetic") && !summary.contains("Вода") && !summary.contains(DIR));
        ok(summary.contains("settings=NOT_VERIFIED"));
        var first=encrypted(snapshot(6));var second=encrypted(snapshot(7));
        report.reset();
        try{
            System.setOut(new PrintStream(report));
            CompareProfileArchives.compare(first,second);
        }finally{System.setOut(before);}
        summary=report.toString(StandardCharsets.UTF_8);
        for(String label:List.of("settings.usage","soundFiles","database","imageFiles"))
            ok(summary.contains(label+" onlyFirst=0 onlySecond=0 same=0 changed=1"));
        ok(summary.contains("settings.voice onlyFirst=0 onlySecond=0 same=1 changed=0"));
        ok(summary.contains("settings.calls onlyFirst=1 onlySecond=0 same=0 changed=0"));
        ok(summary.contains("settings.other onlyFirst=0 onlySecond=1 same=0 changed=0"));
        ok(summary.contains("statisticsEvents=NOT_VERIFIED automaticMerge=false"));
        for(String secret:List.of("synthetic","sensitive","private-value","clinical.rdb","sample.AAC","aac_usage"))
            ok(!summary.contains(secret));
        reject(snapshot(8));
        // Same declared paths and labels can still point at different photo contents.
        String privatePath="external-0/NovaRehab/icons/patient/hidden.png";
        for(var inventory:List.of(a,b)){
            inventory.entries.get("synthetic_1").put("imagePath","hidden.png").put("iconSource","PATIENT_PHOTO");
            inventory.entries.get("synthetic_2").put("imagePath","patient/hidden.png");
            inventory.entries.get("synthetic_3").put("imagePath","icons/system/alternate.png");
            inventory.entries.get("synthetic_4").put("imagePath","/other/hidden.png");
            inventory.entries.get("synthetic_5").put("imagePath","patient/../hidden.png");
            inventory.files.put(privatePath,inventory.files.get(DIR+"/synthetic_photo.png"));
            ok(inventory.declared("synthetic_4")==null && inventory.declared("synthetic_5")==null);
            ok(inventory.reusedImages()==1);
        }
        a.files.put("external-0/NovaRehab/icons/system/alternate.png",a.files.get(DIR+"/aac_items.json"));
        report.reset();
        try{
            System.setOut(new PrintStream(report));
            CompareProfileArchives.compare(a,b);
            CompareProfileArchives.compare(c,a);
        }finally{System.setOut(before);}
        summary=report.toString(StandardCharsets.UTF_8);
        ok(summary.contains("declaredImageDifferent=2 resolvedOnOne=1 unresolvedOnBoth=22"));
        ok(summary.contains("differingSlots=2 differingTopSlots=1"));
        ok(!summary.contains("hidden") && !summary.contains("synthetic") && !summary.contains("Вода"));
        // A submenu flag contains 'icon' but changes navigation, not artwork.
        var left=read(snapshot(0));var right=read(snapshot(0));
        var one=left.entries.get("synthetic_1");var two=right.entries.get("synthetic_1");
        one.put("opensSubicons",true).put("activeForPatient",true);
        two.put("opensSubicons",false).put("activeForPatient",false);
        for(String key:List.of("children","visibleUnderIds")){
            one.put(key,new JSONArray(List.of("synthetic_2","synthetic_3","synthetic_4")));
            two.put(key,new JSONArray(List.of("synthetic_4","synthetic_3","synthetic_2")));
            ok(CompareProfileArchives.reordered(one,two,key));
            ok(!CompareProfileArchives.reordered(one,one,key));
        }
        report.reset();
        try{
            System.setOut(new PrintStream(report));
            CompareProfileArchives.compare(left,right);
        }finally{System.setOut(before);}
        summary=report.toString(StandardCharsets.UTF_8);
        ok(summary.contains("reorderedChildren=1 reorderedVisibility=1 changedActiveFlags=1 changedSubmenuFlags=1"));
        ok(summary.contains("groups={navigation=1}") && summary.contains("differingSlots=0"));
        ok(!summary.contains("synthetic") && !summary.contains("Вода") && summary.contains("activation=false"));
        one.put("children",new JSONArray(List.of("a","b","a")));
        two.put("children",new JSONArray(List.of("b","a","b")));
        ok(!CompareProfileArchives.reordered(one,two,"children"));
        two.put("children",new JSONArray(List.of("b","a","a")));
        ok(CompareProfileArchives.reordered(one,two,"children"));
        reject(snapshot(3));reject(snapshot(4));reject(snapshot(5));
        byte[] corrupt=snapshot(1);corrupt[corrupt.length-5]^=1;reject(corrupt);
        reject(Arrays.copyOf(snapshot(0),100));
        System.out.println("Reviewed encrypted inventories and 25 slots, checks="+checks);
    }
}
