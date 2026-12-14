"""Check visible vanilla-eye pixels (including transparent padding), without OpenGL."""
from pathlib import Path
import os
import subprocess,tempfile,zipfile,io,math
from PIL import Image,ImageChops
GRADLE_HOME = Path(os.environ.get("GRADLE_USER_HOME", Path.home() / ".gradle"))
p=Path(__file__).resolve().parents[1]
with tempfile.TemporaryDirectory(prefix='arcane-eyes-') as temporary:
    fixture=Path(temporary)/'EyeFixture.java'
    fixture.write_text('import br.com.petrick.bausarcanos.GuiVisuals; class EyeFixture {public static void main(String[] args){for(int s=1;s<=5;s++)for(int i=0;i<s;i++){var e=GuiVisuals.eye(s,i);System.out.println(s+","+e.x()+","+e.y()+","+e.scale());}}}')
    rows=subprocess.check_output(['java','-cp',str(p/'build/classes/java/main'),str(fixture)],text=True)
with zipfile.ZipFile(GRADLE_HOME/'caches/forge_gradle/minecraft_repo/versions/1.19.2/client.jar') as archive:
    sprite=Image.open(io.BytesIO(archive.read('assets/minecraft/textures/item/ender_eye.png'))).convert('RGBA').getchannel('A')
layouts={n:[] for n in range(1,6)}
for line in rows.splitlines():
    state,x,y,scale=map(float,line.split(','));layouts[int(state)].append((x,y,16*scale))
for state,eyes in layouts.items():
    assert len(eyes)==state
    for scale in (1,2,3,4):
        for align in (round,math.floor,math.ceil):
            masks=[]
            for x,y,size in eyes:
                assert 1<=x and 1<=y and x+size<=26 and y+size<=26
                icon=sprite.resize((round(size*scale),round(size*scale)),Image.Resampling.NEAREST)
                canvas=Image.new('L',(27*scale,27*scale));canvas.paste(icon,(align(x*scale),align(y*scale)));masks.append(canvas)
            for i,mask in enumerate(masks):
                for other in masks[:i]:assert ImageChops.multiply(mask,other).getbbox() is None,('visible overlap',state,scale,align.__name__)
print('PASS: 5 adaptive layouts, actual vanilla-eye alpha masks, GUI scales 1..4 and three pixel alignments')
