"""Run the Forge-overload regression without a client window (requires Gradle build cache)."""
from pathlib import Path
import os
import subprocess,tempfile
GRADLE_HOME = Path(os.environ.get("GRADLE_USER_HOME", Path.home() / ".gradle"))
p=Path(__file__).resolve().parents[1]
forge=p/'build/fg_cache/net/minecraftforge/forge/1.19.2-43.5.0_mapped_official_1.19.2/forge-1.19.2-43.5.0_mapped_official_1.19.2.jar'
libs=sorted((GRADLE_HOME/'caches/modules-2/files-2.1').rglob('*.jar'))
libs+=sorted((GRADLE_HOME/'caches/forge_gradle/maven_downloader').rglob('*universal.jar'))
cp=':'.join(map(str,[p/'build/classes/java/main',forge,*libs]))
client=GRADLE_HOME/'caches/forge_gradle/minecraft_repo/versions/1.19.2/client.jar'
with tempfile.TemporaryDirectory(prefix='arcane-visual-test-') as out:
    subprocess.run(['java','--add-modules','jdk.compiler','-m','jdk.compiler/com.sun.tools.javac.Main','-cp',cp,'-d',out,str(p/'scripts/VerifyVisualModels.java')],check=True)
    subprocess.run(['java','-cp',out+':'+cp,'br.com.petrick.bausarcanos.VerifyVisualModels',str(p),str(client)],check=True,cwd=out)
