"""Install only validation code in a fresh Forge export at the supplied path."""
from pathlib import Path
import sys
folder = Path("src/main/java/br/com/petrickfaria/minemon/gametest")
target = Path(sys.argv[1]) / folder / "CatalogComparison.java"
text = (Path(__file__).resolve().parents[1] / folder / target.name).read_text()
# Keep server-side shot diagnostics on NeoForge. The reference uses Forge events.
start = text.find('@net.neoforged.fml.common.EventBusSubscriber')
if start != -1:
    end = text.index('    private static final class Sample', start) if '    private static final class Sample' in text else text.index('    static final class Sample', start)
    text = text[:start] + 'public final class CatalogComparison {\n' + text[end:]
text = "\n".join(line for line in text.split("\n") if 'mob.addTag("catalog-combat-probe")' not in line)
text = text.replace("animal.cow.Cow", "animal.Cow").replace(".snapTo(", ".moveTo(")
text = text.replace(".create(level,net.minecraft.world.entity.EntitySpawnReason.TRIGGERED)", ".create(level)")
text = text.replace("hurtOrSimulate(attacker.damageSources().mobAttack", "hurt(net.minecraft.world.damagesource.DamageSource.mobAttack")
text = text.replace("public final class CatalogComparison", """@net.minecraftforge.gametest.GameTestHolder("minemon_bottom")
@net.minecraftforge.gametest.PrefixGameTestTemplate(false)
public final class CatalogComparison""")
text = text.replace("    public static void compare", """    @net.minecraft.gametest.framework.GameTest(template="test_arena", templateNamespace="minemon_bottom", batch="catalog", timeoutTicks=1800)
    public static void compare""")
with target.open("x") as output:
    output.write(text)
