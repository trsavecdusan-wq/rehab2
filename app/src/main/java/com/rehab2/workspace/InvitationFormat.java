package com.rehab2.workspace;

import java.net.URI;
import java.util.regex.*;

/** QR input is data, never a URL to be opened or a server to trust. */
public final class InvitationFormat {
    private static final String CODE="([a-f0-9]{64}\\.[a-f0-9]{48})";
    private static final Pattern APP=Pattern.compile("novarehab://pair\\?invite="+CODE);
    private static final Pattern WEB=Pattern.compile("https://novarehab-backend\\.onrender\\.com/call(?:\\?lang=[a-zA-Z0-9-]{2,20})?#"+CODE);
    private static final Pattern TOKEN=Pattern.compile("[a-zA-Z0-9_-]{43}");

    public static String contact(String raw){
        if(raw==null||raw.length()>300)return null;
        Matcher web=WEB.matcher(raw),app=APP.matcher(raw);
        if(web.matches())return web.group(1);
        return app.matches()?app.group(1):null;
    }
    private static boolean trusted(String base){
        try{
            URI uri=URI.create(base);
            return "https".equals(uri.getScheme())&&uri.getHost()!=null&&uri.getUserInfo()==null&&
                uri.getRawQuery()==null&&uri.getRawFragment()==null&&"".equals(uri.getRawPath());
        }catch(RuntimeException invalid){return false;}
    }
    public static String link(String base,String code){
        if(!trusted(base)||!TOKEN.matcher(code).matches())throw new IllegalArgumentException();
        return base+"/workspace#"+code;
    }
    public static String device(String raw,String base){
        if(raw==null||raw.length()>300||!trusted(base))return null;
        String token=raw.substring(raw.indexOf('#')+1);
        if(!TOKEN.matcher(token).matches())return null;
        return raw.equals(link(base,token))?token:null;
    }
}
