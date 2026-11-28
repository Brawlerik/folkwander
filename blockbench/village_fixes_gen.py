"""Keep naturally generated ruined portals outside settlement candidate areas."""
from pathlib import Path
import zipfile,json
root=Path(__file__).resolve().parent.parent
jar=Path('E:/MinecraftRuns/mcreator-gradle/caches/forge_gradle/minecraft_repo/versions/1.20.1/client-extra.jar')
with zipfile.ZipFile(jar) as z:data=json.loads(z.read('data/minecraft/worldgen/structure_set/ruined_portals.json'))
data['placement']['exclusion_zone']={'other_set':'mythology_olenchik:settlements','chunk_count':12}
p=root/'src/main/resources/olenchik_data/data/minecraft/worldgen/structure_set/ruined_portals.json'
p.parent.mkdir(parents=True,exist_ok=True);p.write_text(json.dumps(data,indent=2),encoding='utf-8')
