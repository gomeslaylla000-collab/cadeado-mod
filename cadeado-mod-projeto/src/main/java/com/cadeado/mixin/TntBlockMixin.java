package com.cadeado.mixin;

import com.cadeado.CadeadoMod;
import net.minecraft.block.TntBlock;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** TNT trancado não vira TNT aceso (redstone/fogo): senão o bloco ficaria e a entidade duplicaria. */
@Mixin(TntBlock.class)
public abstract class TntBlockMixin {
    @Inject(method = "primeTnt(Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/entity/LivingEntity;)V",
            at = @At("HEAD"), cancellable = true)
    private static void cadeado$primeTnt(World w, BlockPos pos, LivingEntity igniter, CallbackInfo ci) {
        if (CadeadoMod.protegido(w, pos)) ci.cancel();
    }
}
