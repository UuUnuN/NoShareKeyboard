"""Rebuild the four vendored JNI libraries with NDK r27d. No downloads by Gradle or app."""
import hashlib, json, os, subprocess, sys, urllib.request
from pathlib import Path

project = Path(__file__).resolve().parents[1]
main = project/'app/src/main'
cache = Path(sys.argv[1]).resolve()
ndk = Path(os.environ['ANDROID_NDK_HOME'])
bin_dir = next((ndk/'toolchains/llvm/prebuilt').glob('*/bin'))
clang = bin_dir / ('clang++.exe' if os.name=='nt' else 'clang++')
url = 'https://raw.githubusercontent.com/fcitx5-android/prebuilt/3f987c60ae1485a7b2a2cf7db301726af4700f29/'
pins = json.loads(Path(__file__).with_name('rime-libs.json').read_text())
targets = {'arm64-v8a':'aarch64','x86_64':'x86_64','armeabi-v7a':'armv7a','x86':'i686'}
libs = ['librime','opencc','marisa','leveldb','yaml-cpp','glog']
for abi, target in targets.items():
    folder = cache/abi
    folder.mkdir(parents=True, exist_ok=True)
    for lib in libs:
        name = ('lib' if lib != 'librime' else '') + lib + '.a'
        path = folder/name
        if not path.exists():
            with urllib.request.urlopen(url+f'{lib}/{abi}/lib/{name}',timeout=90) as reply:
                path.write_bytes(reply.read())
        if hashlib.sha256(path.read_bytes()).hexdigest()!=pins[abi+'/'+name]:
            raise ValueError(f'Invalid archive: {path}')
    dest = main/'jniLibs'/abi
    dest.mkdir(parents=True, exist_ok=True)
    args = ['--target='+target+'-linux-android'+('eabi' if target=='armv7a' else '')+'29',
            '-shared','-fPIC','-fvisibility=hidden','-Wl,-soname,libnoshare_rime.so',
            str(main/'cpp/bridge.cpp'),'-L'+str(folder)]
    args += ' -std=c++17 -O2 -static-libstdc++ -Wl,-z,max-page-size=16384 -Wl,--gc-sections -Wl,--exclude-libs,ALL -Wl,-u,_Z27rime_require_module_grammarv -Wl,-u,_Z28rime_require_module_octagramv -lrime -lopencc -lmarisa -lleveldb -lyaml-cpp -lglog -llog -ldl -lm -latomic -Wl,--no-undefined -s'.split()
    subprocess.run([clang,*args,'-o',dest/'libnoshare_rime.so'],check=True)
    print(abi, 'ready')
