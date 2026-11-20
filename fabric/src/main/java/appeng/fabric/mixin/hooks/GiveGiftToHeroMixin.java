package appeng.fabric.mixin.hooks;

import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.ai.behavior.GiveGiftToHero;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.level.storage.loot.LootTable;
import appeng.shim.neoforged.neoforge.registries.datamaps.builtin.NeoForgeDataMaps;
import appeng.shim.neoforged.neoforge.registries.datamaps.builtin.RaidHeroGift;
import appeng.shim.neoforged.neoforge.shim.DataMapStorage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Applies the {@link NeoForgeDataMaps#RAID_HERO_GIFTS raid hero gifts data map}, like NeoForge's patch: it takes precedence over vanilla's hardcoded
 * gifts, but not over the baby villager gift.
 */
@Mixin(GiveGiftToHero.class)
public abstract class GiveGiftToHeroMixin {

    @Inject(method = "getLootTableToThrow", at = @At("HEAD"), cancellable = true)
    private static void ae2$raidHeroGiftDataMap(Villager villager, CallbackInfoReturnable<ResourceKey<LootTable>> cir) {
        if (!villager.isBaby()) {
            RaidHeroGift gift = DataMapStorage.getData(NeoForgeDataMaps.RAID_HERO_GIFTS, villager.getVillagerData().profession().unwrapKey().orElse(null));
            if (gift != null) {
                cir.setReturnValue(gift.lootTable());
            }
        }
    }
}
