"""Build the Vector CLI adapter; the stock LSPosed helper stays in its original JAR."""
import hashlib
import json
import os
import subprocess
import uuid
import zipfile

from build_setup import BT, JAVA, ROOT, SDK


def main():
    work = ROOT / 'installer/build' / ('vector-' + uuid.uuid4().hex[:10])
    classes = work / 'classes'
    dex = work / 'dex'
    classes.mkdir(parents=True)
    dex.mkdir()
    legacy = ROOT / 'installer/java/CameraLspSetup.java'
    adapter = ROOT / 'installer/java/CameraVectorSetup.java'
    env = dict(os.environ, JAVA_HOME=str(JAVA.parent))
    subprocess.run([JAVA / 'javac.exe', '--release', '8', '-encoding', 'UTF-8',
                    '-cp', SDK, '-d', classes, legacy, adapter], check=True, env=env)
    bytecode = work / 'vector-classes.jar'
    with zipfile.ZipFile(bytecode, 'x') as output:
        for entry in sorted(classes.glob('CameraVectorSetup*.class')):
            output.write(entry, entry.name)
    subprocess.run([BT / 'd8.bat', '--min-api', '31', '--lib', SDK, '--classpath', classes,
                    '--output', dex, bytecode], check=True, env=env)
    result = work / 'camera-vector-setup.jar'
    with zipfile.ZipFile(result, 'x') as output:
        output.write(dex / 'classes.dex', 'classes.dex')
    print(json.dumps(dict(artifact=str(result), sha256=hashlib.sha256(result.read_bytes()).hexdigest(),
                          source_sha256=hashlib.sha256(adapter.read_bytes()).hexdigest())))


if __name__ == '__main__':
    main()
