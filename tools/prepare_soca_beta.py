"""Private, reproducible content overlay. Never edits the input collections or patient files."""
import hashlib
import json
from pathlib import Path
from shutil import copyfile
import zipfile

BASE = Path("build/soca06-review")
OUT = BASE / "beta1"
PACK = Path("ContentPacks/URI_SOCA_06")
OLD = PACK.with_name("URI_SOCA_05")
ARCHIVE_SHA = "61f1411f5119190051334c5de8bb30e484fe6e87cf4528d3f91b68b2d427b295"
# Row numbers refer only to this exact private catalogue. No guessing by translated text.
ALIASES = {
    1:"repeat",2:"help",5:"v4_missing_symbol",6:"thirsty",7:"water",8:"drink_milk",
    9:"tea",10:"coffee",11:"cocoa_drink",12:"juice",14:"lemonade",22:"drink_coca_cola",
    23:"hungry_dessert",24:"hungry_cookies",26:"hungry_cake",28:"hungry_doughnut",
    31:"hungry_kremsnita",39:"hungry_ice_cream",43:"hungry_snack",44:"hungry_chips",
    52:"v4_clothes",53:"pants",69:"pajamas",71:"scarf",72:"gloves",73:"hat",
    78:"underwear",82:"socks",90:"v4_glasses",94:"shoes",
    110:"feeling",111:"happy",114:"good",115:"sad",117:"angry",118:"afraid",119:"bad",
    127:"hungry",129:"food_lunch",130:"food_dinner",132:"bread",134:"hungry_toast",
    144:"hungry_yogurt",161:"hungry_pancakes",168:"hungry_pasta",172:"hungry_rice",
    175:"hungry_fries",179:"hungry_soup",180:"hungry_vegetable_soup",
    191:"hungry_meat",192:"hungry_beef",193:"hungry_pork",194:"hungry_chicken",
    195:"hungry_turkey",196:"hungry_fish",203:"hungry_pleskavica",204:"hungry_cevapcici",
    238:"head",239:"belly",240:"back",242:"ear",243:"nose",244:"neck",248:"mouth",
    251:"tooth",252:"arm",254:"leg",261:"pain",272:"v4_itch",300:"fish",318:"animals",
    319:"dog",320:"cat",322:"horse",331:"rabbit",346:"hungry_vegetables",
    347:"hungry_potato",385:"hungry_fruit",386:"hungry_apple",387:"hungry_pear",
    388:"hungry_banana",393:"hungry_grapes",400:"hungry_kiwi",403:"hungry_blueberries"
}

def span(first,last):
    return list(range(first,last+1))

# Append to established menus. Distinguish fish vs food, language vs tongue,
# the wing of a bird vs a skirt, heel of a shoe vs anatomy, and salad vs lettuce.
ROUTES = {
    "correct_message":[1,2,3,4,5], "thirsty":span(7,22),
    "hungry":[23,43,128,129,130,131,141,168,179,191,211,219,226,346,385,"flavour","side"],
    23:span(24,42),43:span(44,46), "v4_my_things":[52],
    52:span(53,70)+[78,94,"wear","details"],"wear":span(71,77)+span(88,91),
    "details":span(84,87)+[92,93],78:span(79,83),94:span(95,104),
    "feeling":span(111,119), "flavour":[120,121]+span(154,158)+span(164,167),
    128:span(149,153)+span(159,163),131:span(132,140),141:span(142,148),
    168:span(169,171), "side":span(172,178)+span(181,185),179:[180],
    191:span(192,210),211:span(212,216),219:[217,218]+span(220,225),226:span(227,230),
    "pain":[236,"health"],236:[237,238,239,240,"face"]+span(252,260)+[274,275],
    "face":span(241,251),"health":span(262,273)+span(276,279),
    "activity_group":[318],318:span(280,284)+["features"],
    280:span(319,331),281:span(285,290)+[295,296,297]+span(302,309)+[332,333,334],
    282:span(335,340)+[298],283:span(299,301),284:span(291,294),
    "features":span(310,312)+span(341,345),346:span(347,379),385:span(386,413)
}
GROUPS = {
    "flavour":("OKUS IN PRIPRAVA","СМАК І ПРИГОТУВАННЯ",120),
    "side":("JEDI IN PRILOGE","СТРАВИ ТА ГАРНІРИ",172),
    "wear":("DODATKI","АКСЕСУАРИ",71),"details":("DELI OBLAČIL","ДЕТАЛІ ОДЯГУ",87),
    "health":("ZDRAVJE","ЗДОРОВ’Я",277),"face":("GLAVA IN VRAT","ГОЛОВА ТА ШИЯ",238),
    "features":("DELI ŽIVALI","ЧАСТИНИ ТІЛА ТВАРИН",343)
}
def digest(data):
    return hashlib.sha256(data).hexdigest()

def read(p):
    return json.loads(p.read_text(encoding="utf-8-sig"))

def prepare():
    archive=BASE/"native-transport/collection.zip"
    assert digest(archive.read_bytes())==ARCHIVE_SHA
    visual=read(BASE/"visual-review.json")
    withheld={r["path"]:r for r in visual["withheld"]}
    old={r["id"]:r for r in read(OLD/"manifest.json")["icons"]}
    rows=read(PACK/"manifest.json")["items"]
    with zipfile.ZipFile(archive) as z:
        checked={r["id"]:r for r in json.loads(z.read("catalog.json"))["symbols"]}
    assert len(rows)==len(checked)==413 and set(checked)==set(old)
    labels={57:("MAJICA Z DOLGIMI ROKAVI","ФУТБОЛКА З ДОВГИМ РУКАВОМ"),
            83:("HLAČNE NOGAVICE","КОЛГОТКИ"),103:("PETA ČEVLJA","ПІДБОР"),
            282:("ŽUŽELKE IN DRUGE DROBNE ŽIVALI","КОМАХИ ТА ІНШІ ДРІБНІ ТВАРИНИ"),
            286:("SRNICA","КОЗУЛЯ"),349:("ZELENA SOLATA","ЛИСТОВИЙ САЛАТ")}
    directory=OUT/"images"
    directory.mkdir(parents=True,exist_ok=True)
    nodes={}
    ids={}
    files=set()
    def stage(path,expected):
        file=directory/(expected+".png")
        if not file.exists(): copyfile(path,file)
        assert digest(file.read_bytes())==expected
        files.add(file.name)
        return expected
    for i,r in enumerate(rows,1):
        key=r["id"]
        c=checked[key]
        assert c["shared_image_id"]==r["shared_image_id"]
        if r["duplicate_of"]:
            ids[i]=r["duplicate_of"]
            continue
        ids[i]=key
        sl,uk=labels.get(i,(r["sl"],r["uk"]))
        words=[sl,uk] if i in labels else [r["speech_sl"],r["speech_uk"]]
        speech=[s[0]+s[1:].lower() if s.isupper() else s for s in words]
        assert sl and uk and all(speech) and any("А"<=x<="я" or x in "ІЇЄҐіїєґ" for x in uk)
        original=old[key]
        node=dict(id=key,alias=ALIASES.get(i,""),sl=sl,uk=uk,speech=speech,
                  original=stage(OLD/original["path"],original["sha256"]))
        for style in ["realistic","illustrated"]:
            path=r[style+"_path"]
            sha=r[style+"_sha256"]
            assert c[style+"_sha256"]==sha and path==c[style+"_path"]
            if path in withheld:
                assert withheld[path]["sha256"]==sha
            else:
                node[style]=stage(PACK/path,sha)
        nodes[key]=node
    # Row 146 has a different drawing of the same cream as row 40.
    assert len(nodes)==377 and ids[146]==ids[40] and set(ids.values())==set(nodes)
    for name,(sl,uk,illustration) in GROUPS.items():
        key=ids[name]="soca_group_"+name
        nodes[key]=dict(nodes[ids[illustration]],id=key,alias="",sl=sl,uk=uk,speech=["",""],group=True)
    def link(k):
        return ids.get(k,k)
    edges={link(k):list(dict.fromkeys(map(link,values))) for k,values in ROUTES.items()}
    for n in (6,110,127,261):
        edges[link(n)]=edges.pop(ALIASES[n])
    assert set(nodes)==set(v for vs in edges.values() for v in vs)|{ids[n] for n in (6,110,127,261)}
    assert len(set(ALIASES.values()))==len(ALIASES)
    assert set(files)=={p.name for p in directory.glob("*.png")}
    data=json.dumps(dict(nodes=list(nodes.values()),edges=edges),ensure_ascii=False,
                    sort_keys=True,separators=(",",":")).encode()
    (OUT/"index.json").write_bytes(data)
    print("index",digest(data),"files",len(files),"canonical",len(nodes)-len(GROUPS))
    print("Screened available", {s:sum(s in x and not x.get("group") for x in nodes.values()) for s in ("realistic","illustrated")})

if __name__=="__main__":
    prepare()
