"""Add a test to a disposable Forge archive, leaving production code untouched."""
import sys
from pathlib import Path

folder = Path("src/main/java/br/com/petrickfaria/minemon/gametest")
target = Path(sys.argv[1]) / folder / "GyaradosCycles.java"
source = (Path(__file__).resolve().parents[1] / folder / target.name).read_text()
source = source.replace("public final class GyaradosCycles", """@net.minecraftforge.gametest.GameTestHolder("minemon_bottom")
@net.minecraftforge.gametest.PrefixGameTestTemplate(false)
public final class GyaradosCycles""").replace("BlockPos.containing(", "new BlockPos(")
with target.open("x") as out:
    out.write(source.rstrip()[:-1])
    for depth in (8, 14, 20):
        out.write(f'''
    @net.minecraft.gametest.framework.GameTest(template="test_arena", templateNamespace="minemon_bottom", batch="cycle_{depth}", timeoutTicks=4600)
    public static void cycle{depth}(GameTestHelper h) {{ run(h, {depth}); }}
''')
    out.write("}\n")
