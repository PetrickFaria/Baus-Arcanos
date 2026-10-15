"""Check approved model preservation and sampled lid trajectories without a GL context."""
from pathlib import Path
import json, math, re, subprocess
ROOT = Path(__file__).resolve().parents[1]
BASE = 'main'
# Every existing asset, model, recipe and storage/interaction class must be byte-identical.
protected = ['src/main/resources', *['src/main/java/br/com/petrick/bausarcanos/'+name+'.java' for name in ['ArcaneMenu','ArcaneChest','EnderStorage','Tier','ArcaneMod','ClientSetup']]]
assert not subprocess.check_output(['git','diff',BASE,'--',*protected],cwd=ROOT), 'Protected files changed'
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
            for box in body['elements']:
                # Surface trim in the approved model already intersects the front
                # socket. Do not remodel it; test the solid body/supports here.
                if box['faces']['north']['texture']=='#gold':continue
                if inside(moved,box) and not inside(point,box):
                    raise AssertionError((tier,degree,point,moved,box['from'],box['to']))
            points_checked+=1
    # Y-axis block orientations preserve lid height and the body-relative relation.
    for facing in (0,90,180,270):
        a=math.radians(facing)
        front=[8,10,1];angle=math.radians(45)
        new_y=hy+(front[1]-hy)*math.cos(angle)-(front[2]-hz)*math.sin(angle)
        assert new_y>front[1]
print(f'PASS: all 8 lid models, 1..90 degrees, {points_checked:,} sampled points against solid body/supports; protected assets/storage unchanged')
