"""Local review sheets only; source pixels/files and activation state are never changed."""
import argparse, json, math
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont

def render(source, destination, font):
    source, destination = Path(source), Path(destination)
    destination.mkdir(parents=True, exist_ok=True)
    rows = json.loads((source/'manifest.json').read_text(encoding='utf-8'))['items']
    text = ImageFont.truetype(str(font), 16)
    small = ImageFont.truetype(str(font), 13)
    unique = [r for r in rows if r['id'] == r['shared_image_id']]
    for page in range(math.ceil(len(unique)/12)):
        canvas = Image.new('RGB', (1680, 1590), '#e7eaef'); draw = ImageDraw.Draw(canvas)
        draw.text((12,8), f'URI SOČA 0.6 – pregled {page+1} – REFERENCA / A svetlo / B svetlo / A temno / B temno', font=text, fill='black')
        for n, row in enumerate(unique[page*12:(page+1)*12]):
            x=(n%2)*840+10; y=(n//2)*258+40
            draw.text((x,y), row['id']+' | '+row['sl'],font=text,fill='black')
            draw.text((x,y+23),row['uk'],font=small,fill='black')
            for col,(field,bg) in enumerate([('reference','white'),('illustrated_path','white'),('realistic_path','white'),('illustrated_path','#182536'),('realistic_path','#182536')]):
                tile=Image.new('RGBA',(158,180),bg)
                with Image.open(source/row[field]) as original:
                    scaled=original.convert('RGBA');scaled.thumbnail((150,172))
                    tile.alpha_composite(scaled,((158-scaled.width)//2,(180-scaled.height)//2))
                canvas.paste(tile.convert('RGB'),(x+col*164,y+49))
        canvas.save(destination/f'review-{page+1:02}.png')
    print(json.dumps({'sheets':math.ceil(len(unique)/12),'unique_pairs':len(unique),'review_status':'NOT_YET_REVIEWED'}))

if __name__=='__main__':
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--source',required=True,type=Path)
    parser.add_argument('--destination',required=True,type=Path)
    parser.add_argument('--font',required=True,type=Path)
    args=parser.parse_args();render(args.source,args.destination,args.font)
