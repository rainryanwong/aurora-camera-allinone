"""Exercise the Vector adapter offline against the CLI's returned data shapes."""
import subprocess
import uuid
from run import HERE, ROOT, JAVA, GSON, FIX


def main():
    work = HERE / 'build' / ('vector-' + uuid.uuid4().hex[:10])
    fixtures = work / 'fixtures'
    for name, text in FIX.items():
        path = fixtures / name
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(text, encoding='utf-8')
    classes = work / 'classes'
    classes.mkdir()
    sources = ROOT / 'installer/java'
    subprocess.run([JAVA / 'javac.exe', '--release', '8', '-encoding', 'UTF-8', '-cp', GSON,
                    '-d', classes, sources / 'CameraVectorSetup.java', sources / 'CameraLspSetup.java',
                    HERE / 'VectorSetupTest.java', *fixtures.rglob('*.java')], check=True)
    subprocess.run([JAVA / 'java.exe', '-cp', str(classes) + ';' + str(GSON),
                    'VectorSetupTest', work / 'private'], check=True)


if __name__ == '__main__':
    main()
