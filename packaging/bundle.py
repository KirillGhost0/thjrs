"""Package the actual successfully compiled and reobfuscated mod into our existing Forge profile."""
from pathlib import Path
import json, zipfile
ROOT = Path(__file__).resolve().parents[1]
jar = ROOT / 'build/libs/construct-for-space-1.20.1-3.0.0.jar'
base = ROOT / 'packaging/base-pack.zip'
out = ROOT / 'build/Create_Nichirin_Dragons_1.20.1_v0.3.0-alpha_CurseForge.zip'
required = {'META-INF/mods.toml','pack.mcmeta','com/constructforspace/ConstructForSpace.class',
            'com/constructforspace/Packets.class','com/constructforspace/InventoryFill.class',
            'com/constructforspace/client/CatalogScreen.class',
            'assets/constructforspace/lang/ru_ru.json','assets/constructforspace/lang/en_us.json'}
with zipfile.ZipFile(jar) as j:
    assert j.testzip() is None
    assert required.issubset(j.namelist()), 'Incomplete JAR'
    assert 'META-INF/neoforge.mods.toml' not in j.namelist()
    for name in required:
        if name.endswith('.class'):
            data=j.read(name)
            assert data[:4] == b'\xca\xfe\xba\xbe' and int.from_bytes(data[6:8],'big') == 61, 'Expected Java 17 bytecode'
with zipfile.ZipFile(base) as src:
    m = json.loads(src.read('manifest.json'))
    assert m['minecraft']['version'] == '1.20.1'
    assert any(loader['id']=='forge-47.4.20' for loader in m['minecraft']['modLoaders'])
    assert len(m['files']) == 52
    m['version'] = '0.3.0-alpha-cfs'
    override = m['overrides'].rstrip('/')
    jar_name = override + '/mods/' + jar.name
    assert jar_name not in src.namelist()
    with zipfile.ZipFile(out, 'w', compression=zipfile.ZIP_DEFLATED) as dst:
        for entry in src.infolist():
            if entry.filename == 'manifest.json':
                dst.writestr(entry, json.dumps(m, indent=2, ensure_ascii=False))
            elif entry.filename == 'modlist.html':
                html=src.read(entry).decode('utf-8')
                html=html.replace('</ul>', '<li>Construct for Space — '+jar.name+' (local mod)</li></ul>', 1)
                dst.writestr(entry, html)
            else:
                dst.writestr(entry, src.read(entry))
        dst.write(jar, jar_name)
        dst.writestr(override + '/Construct-for-Space-RU.txt', 'Construct for Space 3.0.0, Forge 1.20.1. Обычная палка + Alt+F. Сборка v0.2.0 сохранена, добавлен локальный JAR. Проверьте запуск в новом мире. На сервере мод также должен быть установлен.\n')
with zipfile.ZipFile(out) as check:
    assert check.testzip() is None
    assert check.read(jar_name) == jar.read_bytes()
print(out)
