"""Read-only, derived views of the original 88 acceptance criteria. No authorizations."""
from pathlib import Path
import csv
import re
import sys

DOCS = Path(__file__).resolve().parents[1]/"docs"
PHASES=("F1","F2","F3","F4")
PRIVATE = set("ROLE01 ROLE03 DEV01 DEV02 DEV03 DEV04 DEV05 SET02 SET03 DIST01 LIC03 MOD01 MOD02 MOD03".split())


def require(ok, message):
    if not ok:
        raise ValueError(message)


def groups(core, extensions, doc):
    mapping = {"F1": set(core)}
    require(len(core)==60 and len(extensions)==28 and not set(core).intersection(extensions),
            "Expected the original two registers")
    lines = re.findall(r"^- (F\d+) · ([^\n·]+) · ([^\n]+)$",doc,re.M)
    require([p for p,_,_ in lines]==list(PHASES),"Missing or repeated phase")
    used=set(core)
    for phase,_,ids in lines:
        values=ids.split()
        require(values and len(values)==len(set(values)) and used.isdisjoint(values),"Duplicate phase ID")
        mapping.setdefault(phase,set()).update(values)
        used.update(values)
    require(used==set(core)|set(extensions),"Missing or unknown requirement")
    require(mapping["F1"]==set(core)|PRIVATE,"Changed private scope")
    require(mapping["F2"]=={"ROLE02","SET01","SET04"} and
            mapping["F3"]=={k for k in extensions if k.startswith(("ORG","DESK"))} and
            mapping["F4"]=={"DIST02","LIC01","LIC02","LIC04"},"Incorrect deferred scope")
    return mapping


def selection(phase, mapping, rows):
    require(phase in PHASES and len(rows)==88 and {r[1] for r in rows}==set.union(*mapping.values()),
            "Invalid source matrix")
    result=[]
    for row in rows:
        if row[1] not in mapping[phase]:
            continue
        require(len(row)==12 and row[3].strip() and row[4:]==["NEPREVERJENO"]*5+["","","ČAKA"],
                "Only blank physical templates are permitted")
        copy=row.copy()
        if row[1]=="S0.8":
            copy[3]=(f"Preglej vseh {len(mapping[phase])-1} drugih zahtev F1, odprte pogoje in dokaze "
                     "štirih naprav. Potrebna je ločena odločitev uporabnika za zasebni preizkus. "
                     "Skupni sprejem 88 zahtev ostane ločen.")
        if row[1]=="DIST01":
            copy[3]+=" Obvezno tudi dovoljenje za zasebno rabo vsake vključene vsebine."
        result.append(copy)
    require(len(result)==len(mapping[phase]),"Duplicate or missing criterion")
    return result


def verify(core,extensions,phase=None):
    doc=(DOCS/"BETA_PHASE_REGISTER.md").read_text(encoding="utf-8")
    mapping=groups(core,extensions,doc)
    with (DOCS/"BETA_1_PHYSICAL_88.csv").open(newline="",encoding="utf-8") as f:
        header,*rows=csv.reader(f,strict=True)
    views={p:selection(p,mapping,rows) for p in PHASES}
    require(views["F1"][-1][1]=="S0.8" and "73 drugih zahtev F1" in views["F1"][-1][3]
            and "87" in rows[-1][3],"Private and overall review scopes must stay separate")
    if phase:
        writer=csv.writer(sys.stdout,quoting=csv.QUOTE_ALL)
        writer.writerows([header,*views[phase]])
    else:
        for bad in (doc.replace("DEV04 ","",1),doc.replace("DEV04 ","DEV04 DEV04 ",1),
                    doc.replace("DEV04 ","ZZ99 ",1),doc.replace("DEV04 ","SET04 ",1).replace("SET01 SET04","SET01 DEV04",1)):
            try:
                groups(core,extensions,bad)
            except ValueError:
                continue
            raise ValueError("Missing or misplaced requirement survived")
        print("Private scope verified", {k:len(v) for k,v in views.items()}, "no acceptance granted")
    return mapping


if __name__=="__main__":
    from check_feature_register import required, check_extensions
    import contextlib
    import io
    if len(sys.argv)!=2 or sys.argv[1] not in PHASES:
        raise SystemExit("Select F1, F2, F3 or F4")
    with contextlib.redirect_stdout(io.StringIO()):
        extensions=check_extensions()
    verify(required,extensions,sys.argv[1])
