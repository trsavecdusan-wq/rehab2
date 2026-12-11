package com.rehab2.settings;
import java.util.*;

/** Strict bounded RFC4180-style semicolon CSV. Never evaluates content. */
public final class SafeCsv {
    // Shared reports currently use 26 columns; importers still enforce their exact schema.
    public static final int MAX_COLUMNS=32;
    private SafeCsv(){}
    public static String safe(String value){
        int start=0;while(start<value.length()&&Character.isWhitespace(value.charAt(start)))start++;String s=value.substring(start);return value.startsWith("'")||(!s.isEmpty()&&"=+-@".indexOf(s.charAt(0))>=0)||value.startsWith("\t")||value.startsWith("\r")?"'"+value:value;
    }
    public static String plain(String value){
        if(value.startsWith("'")&&!value.substring(1).equals(safe(value.substring(1))))return value.substring(1);return value;
    }
    public static String write(List<List<String>> rows){StringBuilder b=new StringBuilder("\uFEFF");for(List<String> row:rows){for(int i=0;i<row.size();i++){if(i>0)b.append(';');b.append('"').append(safe(row.get(i)).replace("\"","\"\"")).append('"');}b.append("\r\n");}return b.toString();}
    public static List<List<String>> read(String raw){
        if(raw.length()>524288)throw new IllegalArgumentException("CSV_TOO_LARGE");
        if(raw.startsWith("\uFEFF"))raw=raw.substring(1);
        List<List<String>> result=new ArrayList<>();List<String> row=new ArrayList<>();StringBuilder cell=new StringBuilder();boolean quoted=false,closed=false;
        for(int i=0;i<raw.length();i++){char ch=raw.charAt(i);if(ch==0)throw new IllegalArgumentException("CSV_NUL");
            if(quoted){if(ch=='"'){if(i+1<raw.length()&&raw.charAt(i+1)=='"'){cell.append('"');i++;}else{quoted=false;closed=true;}}else cell.append(ch);}
            else if(ch=='"'){if(cell.length()!=0||closed)throw new IllegalArgumentException("CSV_QUOTE");quoted=true;}
            else if(ch==';'||ch=='\r'||ch=='\n'){
                row.add(plain(cell.toString()));cell.setLength(0);closed=false;if(row.size()>MAX_COLUMNS)throw new IllegalArgumentException("CSV_COLUMNS");
                if(ch!=';'){if(ch=='\r'&&i+1<raw.length()&&raw.charAt(i+1)=='\n')i++;result.add(row);row=new ArrayList<>();if(result.size()>500)throw new IllegalArgumentException("CSV_ROWS");}
            }else {if(closed)throw new IllegalArgumentException("CSV_TRAILING");if(ch==0)throw new IllegalArgumentException("CSV_NUL");cell.append(ch);}
            if(cell.length()>4096)throw new IllegalArgumentException("CSV_CELL_TOO_LARGE");
        }
        if(quoted)throw new IllegalArgumentException("CSV_UNCLOSED");if(cell.length()>0||closed||!row.isEmpty()){row.add(plain(cell.toString()));if(row.size()>MAX_COLUMNS)throw new IllegalArgumentException("CSV_COLUMNS");result.add(row);if(result.size()>500)throw new IllegalArgumentException("CSV_ROWS");}
        return result;
    }
}
