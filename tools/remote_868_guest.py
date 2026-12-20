"""Only the newly spawned, empty hosted AVD. Never exports UI dumps or screenshots."""
import itertools
import json
import os
from pathlib import Path
import re
import sys
import struct
import subprocess as sp
import time
from xml.etree import ElementTree as ET
from remote_868_build import guard, require, sha

PKG = "com.rehab2"
SERIAL = "emulator-5554"


def main():
    guard()
    def isolated():
        links=sp.check_output(["/usr/sbin/ip","-j","link","show"],text=True)
        require(os.getuid()!=0 and [x["ifname"] for x in json.loads(links)]==["lo"],
                "requires isolated unprivileged loopback runner")
        for family in ["-4","-6"]:
            require(not sp.check_output(["/usr/sbin/ip",family,"route","show","default"]),
                    "external network route")
    isolated()
    home = Path(os.environ["ANDROID_HOME"])
    out = Path(os.environ["RUNNER_TEMP"])/"lab868"
    preflight = sys.argv[1:]==["--preflight"]
    pins = {} if preflight else json.loads((out/"pin").read_text())
    tool = home/"platform-tools/adb"
    require(not any(k in os.environ for k in ("ADB_SERVER_SOCKET","ANDROID_SERIAL","ANDROID_ADB_SERVER_ADDRESS")),
            "unexpected bridge")
    require(len(sp.check_output([tool,"devices"],text=True).strip().splitlines())==1,"runner is not empty")
    log=Path(os.environ["RUNNER_TEMP"])/"avd-boot.log"
    emu = sp.Popen([home/"emulator/emulator","-avd","disposable868","-port","5554","-no-window",
                    "-no-snapshot","-no-boot-anim","-noaudio","-gpu","swiftshader","-memory","2048",
                    "-partition-size","3072","-cores","2",
                    "-camera-back","none","-camera-front","none"],
                   stdout=log.open("wb"),stderr=sp.STDOUT)
    def adb(*args, binary=False):
        if emu.poll() is not None:
            for line in log.read_text(errors="replace").splitlines()[-60:]:
                if re.search("error|fatal|space|panic|unknown|invalid|fail|support|skin|permission",line,re.I):
                    print("AVD:",line[:180])
            raise ValueError(f"AVD exited {emu.returncode}")
        return sp.check_output([tool,"-s",SERIAL,*args],text=not binary,timeout=100)
    def sh(*args):
        return adb("shell",*args).strip()
    def offline():
        require(sh("settings","get","global","airplane_mode_on")=="1","guest not isolated")
        # A virtual next hop can survive airplane mode. Enforce isolation outside QEMU.
        isolated()
        require(sh("settings","get","global","wifi_on") in ("0","3"),"guest wifi active")
    def surface(width,height,contact_code=None):
        size=sh("wm","size")
        sizes=[tuple(map(int,t)) for t in re.findall(r"(\d+)x(\d+)",size)]
        require(sizes and sizes[-1]==(width,height),f"wrong Android logical display: {sizes} requested {width}x{height}")
        # Only the localized negative action of the known one-off import
        # offer. Never open an import, accept permissions or log UI text.
        offers=[]
        focused,ids=False,{}
        for language in ("sl","uk"):
            path=Path("candidate/app/src/main/assets/localization")/(language+".json")
            catalog=json.loads(path.read_text(encoding="utf-8-sig"))
            offers.append((catalog["screen.personalOffer.title"],catalog["screen.callUpdate.later"]))
        for _ in range(8):
            time.sleep(2)
            sh("uiautomator","dump","/data/local/tmp/lab.xml")
            root = ET.fromstring(adb("exec-out","cat","/data/local/tmp/lab.xml"))
            nodes = list(root.iter("node"))
            deny = [n for n in nodes if n.get("resource-id")==
                    "com.android.permissioncontroller:id/permission_deny_button"]
            if deny:
                x,y,r,b = bounds(deny[0])
                sh("input","tap",str((x+r)//2),str((y+b)//2))
                continue
            app_nodes=[n for n in nodes if n.get("package")==PKG]
            later=[n for title,label in offers for n in app_nodes
                   if n.get("resource-id")=="android:id/button2" and n.get("text")==label and
                   n.get("enabled")=="true" and n.get("clickable")=="true" and
                   any(m.get("text")==title for m in app_nodes)]
            if len(later)==1:
                x,y,r,b=bounds(later[0])
                sh("input","tap",str((x+r)//2),str((y+b)//2))
                print("Verified initial optional import prompt; selected later")
                continue
            if contact_code:
                focused=any("CallPhoneActivity" in line and PKG in line and "ResumedActivity" in line
                            for line in sh("dumpsys","activity","activities").splitlines())
                ids={n.get("resource-id","").split("/")[-1]:n for n in app_nodes}
                if not focused or not app_nodes:
                    continue
                require("mainAacGridContainer" not in ids,"unexpected patient grid")
                if contact_code==11288:
                    if not {"phonePatientName","phoneStartCall","phoneSettings"}<=ids.keys():
                        continue
                    require(ids["phonePatientName"].get("text")=="Fixture A","wrong synthetic identity")
                    call=ids["phoneStartCall"]
                    x,y,r,b=bounds(call)
                    require(0<=x<r<=width and 0<=y<b<=height and call.get("enabled")=="false",
                            "offline action must be visible and disabled")
                print("Verified contact activity",contact_code,width,height)
                return True
            if any(n.get("resource-id")==PKG+":id/mainAacGridContainer" for n in nodes):
                break
        if contact_code:
            print("No matching contact surface",contact_code,focused,
                  [k for k in ("phonePatientName","phoneStartCall","phoneSettings","mainAacGridContainer") if k in ids])
            return False
        require(sh("pidof",PKG),"app not running")
        if not any(n.get("package")==PKG for n in nodes):
            print("Foreground system window, guest app obscured")
            return False
        image = adb("exec-out","screencap","-p",binary=True)
        require(image.startswith(b"\x89PNG") and len(image)>5000,"empty guest frame")
        raster=struct.unpack(">II",image[16:24])
        print("Physical and logical sizes",sizes,"PNG raster",raster)
        require(raster in sizes, "frame unrelated to display")
        grid = next((n for n in nodes if n.get("resource-id")==PKG+":id/mainAacGridContainer"),None)
        area = grid if grid is not None else root
        buttons = [bounds(n) for n in area.iter("node") if n.get("package")==PKG and
                   n.get("clickable")=="true" and n.get("content-desc")]
        print("Guest frame",width,height,"grid",grid is not None,"labelled actions",len(buttons))
        if grid is None or len(buttons)!=25:
            return False
        left,top,right,bottom = bounds(grid)
        require(right-left>=width*0.75 and bottom>top and bottom<=height, "incorrect grid viewport")
        for x,y,r,b in buttons:
            require(0<=x<r<=width and 0<=y<b<=height,"tile clipped")
        for (x,y,r,b),(u,v,w,h) in itertools.combinations(buttons,2):
            require(max(x,u)>=min(r,w) or max(y,v)>=min(b,h),"tiles overlap")
        labels = [(bounds(n),n.get("content-desc")) for n in area.iter("node") if n.get("package")==PKG
                  and n.get("clickable")=="true" and n.get("content-desc")]
        return [v for box,v in sorted(labels,key=lambda entry:(entry[0][1],entry[0][0]))]
    def bounds(node):
        return tuple(map(int,re.findall(r"-?\d+",node.get("bounds"))))
    try:
        time.sleep(4)
        for tick in range(120):
            try:
                if sh("getprop","sys.boot_completed")=="1":
                    break
            except sp.CalledProcessError:
                pass
            time.sleep(2)
        else:
            raise TimeoutError("guest boot")
        require("1" in (sh("getprop","ro.kernel.qemu"),sh("getprop","ro.boot.qemu")) and sh("getprop","ro.build.version.sdk")=="34","not API 34 AVD")
        print("API 34 disposable emulator booted")
        sh("svc","wifi","disable")
        sh("svc","data","disable")
        sh("cmd","connectivity","airplane-mode","enable")
        sh("wm","density","320")
        sh("wm","size","720x1600")
        time.sleep(3)
        require(not sh("pm","list","packages",PKG),"preexisting package")
        offline()
        if preflight:
            print("Empty offline Android 14 available")
            return
        if "trial" in pins:
            from remote_868_side import exercise
            exercise(out, pins, adb, sh, offline)
            return
        contact=pins.get("role")=="contact"
        initial = None
        # A harmless canary in the app's external files, on the empty guest only.
        from restore_858 import origin_for
        _, _, live, _ = origin_for("868" if "11056" in pins else "858")
        code = live[2]
        require(not ("11056" in pins and "11046" in pins), "ambiguous starting APK")
        if "cold" in pins:
            require(contact and code==11056 and set(pins)=={"11056","11288","cold","role","probe"},
                    "wrong cold lab scope")
            from remote_868_cold import exercise
            exercise(out, pins, tool, SERIAL, adb, sh, offline, surface)
            return
        marker="/sdcard/Android/data/com.rehab2/files/f1-recovery-test.txt"
        layouts = []
        launches = []
        contact_results = []
        layout_only = set(pins)=={"11288"}
        order=[]
        for n in ([11288] if layout_only else [code,11288,11289] if "11289" in pins else [code,11288]):
            offline()
            apk = out/f"{n}.apk"
            require(pins[str(n)]==sha(apk),"fixture changed")
            require("Success" in adb("install",*(["-r"] if initial else []),str(apk)), "installation")
            state = sh("dumpsys","package",PKG)
            require(f"versionCode={n} " in state and "versionName="+("1.2.1100" if n==11288 else live[1]) in state,
                    "version")
            uid = sh("pm","list","packages","-U",PKG)
            identity = (uid, re.search(r"firstInstallTime=(.+)",state)[1])
            require(PKG in uid and (initial is None or identity==initial),"not in place")
            initial = identity
            if not layout_only:
                if n==code:
                    require(sha(out/"probe.apk")==pins["probe"],"probe changed")
                    require("Success" in adb("install","-t",str(out/"probe.apk")),"probe install")
                result=sh("am","instrument","-w","-e","role","contact" if contact else "patient","org.example.rehearsal/.Check")
                require(f"INSTRUMENTATION_RESULT: result=verified{n}" in result and
                        "INSTRUMENTATION_CODE: -1" in result, "synthetic settings failed "+str(n))
                print("Verified synthetic language and device-bound connection",n)
            for w,h in ([(720,1600),(1600,2400)] if layout_only or (contact and n==11288) else [(720,1600)]):
                sh("wm","size",f"{w}x{h}")
                require("Status: ok" in sh("am","start","-W","-n",PKG+"/.MainActivity"),"startup")
                print("Verified package",n,"single installation")
                try:
                    visible = surface(w,h,n if contact else None)
                except (ValueError,sp.CalledProcessError,ET.ParseError) as err:
                    print("Guest UI failure", type(err).__name__, str(err) if isinstance(err,ValueError) else "")
                    visible=False
                if not layout_only:
                    if n==code:
                        sh("mkdir","-p",marker.rsplit("/",1)[0])
                        sh("test ! -e "+marker+" && echo syntheticFixture > "+marker)
                    require(sh("cat",marker)=="syntheticFixture","external file not preserved")
                    print("Verified synthetic external marker",n)
                launches.append(bool(sh("pidof",PKG)))
                if contact:
                    contact_results.append(bool(visible))
                if n==11288:
                    layouts.append(bool(visible))
                    order.append(visible)
                offline()
                sh("am","force-stop",PKG)
        print("Launches still running",launches,"Contact surfaces" if contact else "Candidate grid geometry",layouts)
        require(all(launches),"guest process stopped")
        if contact:
            require(len(contact_results)==4 and all(contact_results),"contact surfaces not verified across all steps")
        require(layouts and all(layouts),"grid not verified")
        if not layout_only:
            require("11289" in pins,"rollback blocked")
            print("Contact upgrade and recovery in place, role and opt-out preserved" if contact else "Upgrade and recovery in place, candidate phone grid verified")
            return
        require(order[0]==order[1],"different grid order")
        print("Same 25 labelled positions across phone and tablet, no geometry overlap")
        require(layout_only or "11289" in pins, "rollback blocked")
    finally:
        emu.terminate()
        try:
            emu.wait(timeout=15)
        except sp.TimeoutExpired:
            emu.kill()
            emu.wait()


if __name__=="__main__":
    main()
