package br.com.petrickfaria.minemon.mixin;

import br.com.petrickfaria.minemon.item.PokeballItem;
import br.com.petrickfaria.minemon.network.MinemonNetwork;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(CreativeModeInventoryScreen.class)
abstract class CreativeInventoryMixin {
    @Shadow private Slot destroyItemSlot;
    @Shadow private static CreativeModeTab selectedTab;
    @Shadow @Final private static SimpleContainer CONTAINER;

    @Inject(method = "slotClicked", at = @At("HEAD"))
    private void minemon$notifyOccupiedBallDiscard(Slot slot, int slotId, int button, ClickType click, CallbackInfo ci) {
        var player = Minecraft.getInstance().player;
        if (player == null || !player.isCreative() || slot == null || !slot.mayPickup(player)) return;
        var menu = player.inventoryMenu;

        // Creative cursor movements alone are client-side. Report the actual
        // trash click rather than inferring loss from set-slot packets.
        if (slot == destroyItemSlot) {
            if (click == ClickType.QUICK_MOVE) {
                for (int id = 1; id < menu.slots.size(); id++) report(menu.getSlot(id).getItem(), id);
            } else if (click == ClickType.PICKUP) {
                report(menu.getCarried(), -1);
            }
        } else if (selectedTab.getType() != CreativeModeTab.Type.INVENTORY) {
            if (click == ClickType.SWAP && slot.container == CONTAINER && slot.hasItem() && Inventory.isHotbarSlot(button)) {
                int target = 36 + button;
                report(menu.getSlot(target).getItem(), target);
            } else if (click == ClickType.PICKUP && slot.container == CONTAINER && (button == 0 || button == 1)
                    && (button == 1 || !ItemStack.isSameItemSameComponents(menu.getCarried(), slot.getItem()))) {
                report(menu.getCarried(), -1);
            } else if (click == ClickType.QUICK_MOVE && slot.container == player.getInventory()
                    && Inventory.isHotbarSlot(slot.getContainerSlot())) {
                int target = 36 + slot.getContainerSlot();
                report(menu.getSlot(target).getItem(), target);
            }
        }
    }

    private static void report(ItemStack stack, int slot) {
        var occupied = PokeballItem.readStoredEntity(stack);
        if (occupied != null && occupied.identity() != null && stack.getCount() == 1) {
            MinemonNetwork.discardCreativeBall(slot, occupied.identity(), occupied.token());
        }
    }
}
