import com.rehab2.workspace.WorkspaceOrigin;
public class WorkspaceOriginTest {
    static final String prod="https://service.invalid", lab="https://beta.example.invalid";
    static void test(String target,boolean debug,String pin,boolean expected){
        if(WorkspaceOrigin.allowed(target,prod,debug,pin)!=expected)throw new AssertionError();
    }
    public static void main(String[] args){
        test(lab,false,"",false);
        test(lab,false,lab,true);
        test(lab,true,"",true);
        test("https://other.invalid",false,lab,false);
        for(String target:new String[]{prod,"https://SERVICE.invalid:443","https://service.invalid.",
                "https://service.invalid@beta.example.invalid","http://beta.example.invalid",
                lab+"/path",lab+"?x",lab+"#a","",null}){
            test(target,true,"",false);test(target,false,target,false);
        }
        test("https://127.0.0.1",false,"https://127.0.0.1",false);
        System.out.println("WorkspaceOrigin: private pin, release default, production and URI checks passed");
    }
}
