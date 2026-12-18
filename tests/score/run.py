from pathlib import Path
import subprocess, tempfile
root=Path(__file__).resolve().parent
assert next((root/'src').rglob('TripSafetyScoreCalculator.java')).read_bytes()==next((root.parents[1]/'backend/src').rglob('TripSafetyScoreCalculator.java')).read_bytes(), 'Score source changed'
with tempfile.TemporaryDirectory() as out:
    subprocess.run(['javac','--release','17','-encoding','UTF-8','-d',out,*(str(n) for n in (root/'src').rglob('*.java'))],check=True)
    subprocess.run(['java','-Dfile.encoding=UTF-8','-cp',out,'ScoreCheck'],check=True)
