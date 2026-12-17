import concurrent.futures,json,pathlib,subprocess,tempfile
from PIL import Image, ImageOps
root=pathlib.Path(__file__).resolve().parents[1]
assets=root/'app/assets'
data=json.loads((assets/'routine.json').read_text())
base='https://raw.githubusercontent.com/yuhonas/free-exercise-db/1970b4a8326c2e2f65d289aca7f9b7420fddf48e/exercises'
folders={a['img'][0] for day in data.values() for a in day['exercises'] if isinstance(a['img'],list)}
def fetch(pair):
    folder,num=pair
    dst=assets/'guides'/f'{folder}-{num}.jpg'
    if dst.exists(): return
    with tempfile.TemporaryDirectory() as td:
        file=pathlib.Path(td)/'guide.jpg'
        subprocess.run(['curl','-fsSL','--connect-timeout','6','--max-time','18','--retry','2',f'{base}/{folder}/{num}.jpg','-o',str(file)],check=True)
        with Image.open(file) as im:
            im=ImageOps.exif_transpose(im).convert('RGB')
            im.thumbnail((440,350),Image.Resampling.LANCZOS)
            im.save(dst,optimize=True,quality=78)
with concurrent.futures.ThreadPoolExecutor(max_workers=10) as pool:
    list(pool.map(fetch,[(f,i) for f in sorted(folders) for i in (0,1)]))
print(f'{len(list((assets/"guides").glob("*.jpg")))} compressed source images')
