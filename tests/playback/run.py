"""Run the playback scenarios against the project Java implementation, with in-memory mappers."""
import shutil
import subprocess
import sys
from pathlib import Path
from tempfile import TemporaryDirectory

here = Path(__file__).resolve().parent
backend = here.parents[1] / 'backend'
adapter = here.parent / 'backend/run.py'
with TemporaryDirectory(prefix='playback-') as tmp:
    temp = Path(tmp)
    shutil.copyfile(adapter, temp / 'run.py')
    shutil.copyfile(here / 'Regression.java', temp / 'Regression.java')
    subprocess.run([sys.executable, 'run.py', '--backend', str(backend)], cwd=temp, check=True)
    shutil.copyfile(temp / 'results.tsv', here / 'results.tsv')
