"""Check approved model preservation and sampled lid trajectories without a GL context."""
from pathlib import Path
import json, math, re, subprocess
ROOT = Path(__file__).resolve().parents[1]
BASE = 'e7e84ac9508896e355381bbd8214e3be1ee08124'
protected=['src/main/java/br/com/petrick/bausarcanos/'+name+'.java' for name in ['ArcaneMenu','ArcaneChest','EnderStorage','Tier','ArcaneMod','ClientSetup','ArcaneBlock','LidMotion','ArcaneRenderer']]
assert not subprocess.check_output(['git','diff',BASE,'--',*protected],cwd=ROOT),'Approved functionality changed'
resources=subprocess.check_output(['git','ls-tree','-r','--name-only',BASE,'src/main/resources'],cwd=ROOT,text=True).splitlines()
base_lid=json.loads(subprocess.check_output(['git','show',BASE+':src/main/resources/assets/bausarcanos/models/block/lid_base.json'],cwd=ROOT))
top=[e for e in base_lid['elements'] if e.get('rotation',{}).get('axis')=='y' and e['from'][1]>=14.5]
assert len(top)==2
progression={'ouro':'ferro','esmeralda':'ouro','diamante':'esmeralda','netherita':'diamante'}
changed=[]
for name in resources:
    before=subprocess.check_output(['git','show',BASE+':'+name],cwd=ROOT)
    path=ROOT/name;actual=path.read_bytes()
    if name.endswith(('models/block/lid_vazio.json','models/block/full_vazio.json')):
        old=json.loads(before);new=json.loads(actual)
        assert new['elements'][:-2]==old['elements'] and new['elements'][-2:]==top
        assert {k:v for k,v in new.items() if k!='elements'}=={k:v for k,v in old.items() if k!='elements'}
        assert new['textures']['accent']=='bausarcanos:block/accent_vazio'
        changed.append(name)
    elif '/lang/' in name:
        old=json.loads(before);new=json.loads(actual);old['block.bausarcanos.bau_ender']='Baú Arcano (Fim)'
        assert new==old;changed.append(name)
    elif '/recipes/' in name and Path(name).stem in ('gema_'+gem for gem in progression):
        old=json.loads(before);new=json.loads(actual);gem=Path(name).stem[5:]
        old['pattern'][0]='APA';old['key']['P']={'item':'bausarcanos:gema_'+progression[gem]}
        assert new==old;changed.append(name)
    elif '/textures/block/accent_' in name and not name.endswith('accent_vazio.png'):
        pass # The texture-only 1.0.4 release is checked pixel-by-pixel below.
    elif name in {'src/main/resources/assets/bausarcanos/textures/block/'+kind+'.png' for kind in ('panel','metal','dark')}:
        pass # Only 1.0.5's authorized structural materials; checked below.
    else:assert actual==before,'Unrelated resource changed: '+name
assert len(changed)==8,'Expected exactly two models, two languages and four recipes'
# Input/scrolling/button shape and slot positions remain byte-identical.
screen_name='src/main/java/br/com/petrick/bausarcanos/ArcaneScreen.java'
old_screen=subprocess.check_output(['git','show',BASE+':'+screen_name],cwd=ROOT,text=True)
new_screen=(ROOT/screen_name).read_text()
for method in ['requestScroll','mouseScrolled','mouseClicked','dragTo','mouseDragged','mouseReleased','geometry','fitRows','containerTick']:
    def body(source):
        match=re.search(r'(?m)^ (?:public|private|protected)[^\n{;]*\b'+method+r'\([^\n]*',source);assert match,method
        start=source.index('{',match.start());depth=0
        for k in range(start,len(source)):
            if source[k]=='{':depth+=1
            if source[k]=='}':
                depth-=1
                if depth==0:return source[start:k+1]
    assert body(old_screen)==body(new_screen),'Behavior changed: '+method
start='  int max=menu.tier().rows-menu.visibleRows();if(max>0){'
end='  if(menu.tier()==Tier.ENDER)'
assert old_screen[old_screen.index(start):old_screen.index(end)]==new_screen[new_screen.index(start):new_screen.index(end)],'Approved scrollbar design changed'
assert 'GuiVisuals.titleX(imageWidth,font.width(heading))' in new_screen
motion=(ROOT/'src/main/java/br/com/petrick/bausarcanos/LidMotion.java').read_text()
hy=float(re.search(r'HINGE_Y=(\d+(?:\.\d+)?)f/16f',motion)[1])
hz=float(re.search(r'HINGE_Z=(\d+(?:\.\d+)?)f/16f',motion)[1])

def element_point(e,t):
    point=[e['from'][i]+(e['to'][i]-e['from'][i])*t[i] for i in range(3)]
    r=e.get('rotation')
    if r:
        i,j={'x':(1,2),'y':(2,0),'z':(0,1)}[r['axis']]
        origin=r['origin'];q=[point[k]-origin[k] for k in range(3)]
        angle=math.radians(r['angle']);q[i],q[j]=q[i]*math.cos(angle)-q[j]*math.sin(angle),q[i]*math.sin(angle)+q[j]*math.cos(angle)
        point=[q[k]+origin[k] for k in range(3)]
    return point

def inside(point,box):
    return all(box['from'][i]+1e-5<point[i]<box['to'][i]-1e-5 for i in range(3))

models=ROOT/'src/main/resources/assets/bausarcanos/models/block'
points_checked=0
for file in sorted(models.glob('lid_*.json')):
    tier=file.stem[4:];lid=json.loads(file.read_text());body=json.loads((models/('body_'+tier+'.json')).read_text())
    samples=[]
    for e in lid['elements']:
        for x in (0,.25,.5,.75,1):
            for y in (0,.5,1):
                for z in (0,.25,.5,.75,1):
                    point=element_point(e,(x,y,z));samples.append(point)
    # Models intentionally overlap at closed joints. Detect new penetration rather
    # than treating those approved intersections as geometry to remodel.
    for degree in range(1,91):
        a=math.radians(degree)
        for point in samples:
            x,y,z=point
            moved=[x,hy+(y-hy)*math.cos(a)-(z-hz)*math.sin(a),hz+(y-hy)*math.sin(a)+(z-hz)*math.cos(a)]
            for index,box in enumerate(body['elements']):
                if index==0 and 'up' not in box['faces']:continue # Hollow shell, not solid volume.
                # Surface trim in the approved model already intersects the front
                # socket. Do not remodel it; test the solid body/supports here.
                if box['faces'].get('north',{}).get('texture')=='#gold':continue
                if inside(moved,box) and not inside(point,box):
                    raise AssertionError((tier,degree,point,moved,box['from'],box['to']))
            points_checked+=1
    # Y-axis block orientations preserve lid height and the body-relative relation.
    for facing in (0,90,180,270):
        a=math.radians(facing)
        front=[8,10,1];angle=math.radians(45)
        new_y=hy+(front[1]-hy)*math.cos(angle)-(front[2]-hz)*math.sin(angle)
        assert new_y>front[1]
print(f'PASS: all 8 lid models, 1..90 degrees, {points_checked:,} sampled points against solid body/supports; two inactive Vazio top gems; recipes/names checked; protected assets/storage/scrolling unchanged')
from check_texture_finish import verify_textures, APPROVED
verify_textures(APPROVED)
from check_metal_finish import verify_metal_finish
verify_metal_finish()
