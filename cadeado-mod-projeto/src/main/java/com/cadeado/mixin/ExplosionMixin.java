package com.cadeado.mixin;

import com.cadeado.CadeadoMod;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.explosion.Explosion;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

/** Tira da lista de blocos afetados tudo que está em área trancada (sem drops, sem dupe). */
@Mixin(Explosion.class)
public abstract class ExplosionMixin {
    @Shadow @Final private World world;
    @Shadow public abstract List<BlockPos> getAffectedBlocks();

    @Inject(method = "collectBlocksAndDamageEntities", at = @At("TAIL"))
    private void cadeado$protegerBlocos(CallbackInfo ci) {
        if (CadeadoMod.travas.isEmpty()) return;
        getAffectedBlocks().removeIf(p -> CadeadoMod.protegido(world, p));
    }
}
