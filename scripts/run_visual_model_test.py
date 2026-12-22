"""Run the Minecraft 26.4.1 cuboid model parser regression after a Gradle build."""
from pathlib import Path
import os
import shutil
import subprocess
import tempfile

project = Path(__file__).resolve().parents[1]
gradle = Path(os.environ.get('GRADLE_USER_HOME', Path.home() / '.gradle'))
properties = dict(line.split('=', 1) for line in (project / 'gradle.properties').read_text().splitlines()
                  if '=' in line and not line.startswith('#'))
target = properties['minecraft_version']
forge_version = target + '-' + properties['forge_version']
generated = project / '.gradle/mavenizer/repo/net/minecraftforge/forge' / forge_version
forge = generated / f'forge-{forge_version}.jar'
client = gradle / 'caches/minecraftforge/forgegradle/mavenizer/caches/minecraft_tasks' / target / 'client.jar'
java_home = os.environ.get('JAVA_HOME')
java = str(Path(java_home) / 'bin/java') if java_home else shutil.which('java')
javac = str(Path(java_home) / 'bin/javac') if java_home else shutil.which('javac')
for required in (forge, client):
    if not required.is_file():
        raise SystemExit(f'Build this branch before running the model test. Missing {required}')
libs = sorted((gradle / 'caches/modules-2/files-2.1').rglob('*.jar'))
classpath = os.pathsep.join(map(str, [project / 'build/sourceSets/main', forge, *libs]))
with tempfile.TemporaryDirectory(prefix='arcane-visual-test-') as output:
    subprocess.run([javac, '-cp', classpath, '-d', output, str(project / 'scripts/VerifyVisualModels.java')], check=True)
    subprocess.run([java, '-cp', output + os.pathsep + classpath,
                    'br.com.petrick.bausarcanos.VerifyVisualModels', str(project), str(client)], check=True)
