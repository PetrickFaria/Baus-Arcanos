"""Run the visual regression with the same Minecraft and Forge dependencies as the mod."""
from pathlib import Path
import os
import subprocess

project = Path(__file__).resolve().parents[1]
wrapper = 'gradlew.bat' if os.name == 'nt' else 'gradlew'
subprocess.run([str(project / wrapper), 'verifyVisualModels'], cwd=project, check=True)
