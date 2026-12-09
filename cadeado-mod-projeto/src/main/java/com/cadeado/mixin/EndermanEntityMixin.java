package com.cadeado.mixin;

import com.cadeado.CadeadoMod;
import net.minecraft.block.BlockState;
import net.minecraft.entity.mob.EndermanEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Enderman perto de área trancada não consegue pegar bloco (evita ele "carregar" uma cópia). */
@Mixin(EndermanEntity.class)
public abstract class EndermanEntityMixin {
    @Inject(method = "setCarriedBlock", at = @At("HEAD"), cancellable = true)
    private void cadeado$setCarriedBlock(BlockState state, CallbackInfo ci) {
        if (state == null) return;
        EndermanEntity e = (EndermanEntity) (Object) this;
        if (CadeadoMod.perto(e.getWorld(), e.getBlockPos(), 4)) ci.cancel();
    }
}
