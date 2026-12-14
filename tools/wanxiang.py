"""Prepare NoShare's private offline Pure schema. Python 3.11 + rime_deployer 1.16.1."""
from pathlib import Path
import hashlib, zipfile, subprocess, sys, tempfile, shutil
root = Path(__file__).resolve().parents[1]
out = root / 'app/src/main/assets/wanxiang'
def verify(path, sha):
    with open(path,'rb') as f:
        if hashlib.file_digest(f,'sha256').hexdigest()!=sha: raise ValueError(path)
verify(sys.argv[1],'4e573041c6adf8f04384b72932f9161a21ae705bf464909000abab23e173f383')
verify(sys.argv[2],'8faf066988a00fdd31e0d80f231e0b8db8ea78f3412b3214c700fd3ebb53af0e')
with tempfile.TemporaryDirectory(dir=Path.cwd()) as tmp:
    d = Path(tmp)
    with zipfile.ZipFile(sys.argv[1]) as z:
        for file in z.namelist():
            if file.startswith(('wanxiang_pure.', 'wanxiang_algebra.', 'dicts/')):
                z.extract(file, d)
    schema = d/'wanxiang_pure.schema.yaml'
    original = schema.read_text('utf8')
    schema.write_text(original.split('switches:')[0]+"""
engine:
  processors: [speller, selector, express_editor]
  segmentors: [abc_segmentor, fallback_segmentor]
  translators: [script_translator]
  filters: [uniquifier]
translator:
  dictionary: wanxiang_pure
  enable_completion: true
  enable_sentence: true
  enable_user_dict: false
  enable_encoder: false
  contextual_suggestions: false
  max_homophones: 8
  initial_quality: 3
  spelling_hints: 0
speller:
""" + original.split('\nspeller:\n')[1], 'utf8')
    (d/'default.yaml').write_text('config_version: "1.0"\nschema_list:\n  - schema: wanxiang_pure\nmenu:\n  page_size: 9\n','utf8')
    algebra = d/'wanxiang_algebra.yaml'
    algebra.write_text(algebra.read_text('utf8')+"\ninitials:\n  __append:\n    - abbrev/^([a-z])[a-z]+$/$1/\n    - abbrev/^([zcs]h)[a-z]+$/$1/\n", 'utf8')
    schema.write_text(schema.read_text('utf8').replace('\ngrammar:', '      - wanxiang_algebra:/initials\n\ngrammar:'), 'utf8')
    subprocess.run(['rime_deployer.exe','--build',str(d),str(d),str(d/'build')], cwd=d,check=True)
    out.mkdir(parents=True, exist_ok=True)
    for file in ['default.yaml','wanxiang_pure.schema.yaml','wanxiang_pure.prism.bin','wanxiang_pure.table.bin','wanxiang_pure.reverse.bin']:
        shutil.copyfile(d/'build'/file, out/file)
    shutil.copyfile(sys.argv[2],out/'wanxiang-lts-zh-hans.gram')
    manifest = []
    for file in sorted(out.iterdir()):
        if file.name.endswith(('.yaml','.bin','.gram')):
            with file.open('rb') as f: digest = hashlib.file_digest(f,'sha256').hexdigest()
            manifest.append(f'{digest} {file.stat().st_size} {file.name}')
    (out/'manifest.txt').write_text('\n'.join(manifest)+'\n','ascii')
