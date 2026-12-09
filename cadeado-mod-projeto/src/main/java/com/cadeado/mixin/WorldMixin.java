package com.cadeado.mixin;

import com.cadeado.CadeadoMod;
import net.minecraft.block.BlockState;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Trava global: nenhum bloco existente numa área trancada pode ser trocado por OUTRO tipo de bloco
 * (explosão, fogo, fluido, wither, dragão, zumbi quebrando porta, /fill, etc.).
 * Mudar só o estado do mesmo bloco (abrir porta, botão, plantação) continua funcionando.
 */
@Mixin(World.class)
public abstract class WorldMixin {

    @Inject(method = "setBlockState(Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/BlockState;II)Z",
            at = @At("HEAD"), cancellable = true)
    private void cadeado$setBlockState(BlockPos pos, BlockState novo, int flags, int depth,
                                       CallbackInfoReturnable<Boolean> cir) {
        World w = (World) (Object) this;
        if (CadeadoMod.travas.isEmpty() || w.isClient()) return;
        BlockState atual = w.getBlockState(pos);
        if (atual.isAir() || atual.isOf(novo.getBlock())) return;
        if (CadeadoMod.protegido(w, pos)) cir.setReturnValue(false);
    }

    // breakBlock dropa itens ANTES de trocar o bloco: sem isso, daria para duplicar itens
    @Inject(method = "breakBlock(Lnet/minecraft/util/math/BlockPos;ZLnet/minecraft/entity/Entity;I)Z",
            at = @At("HEAD"), cancellable = true)
    private void cadeado$breakBlock(BlockPos pos, boolean drop, Entity quebrador, int depth,
                                    CallbackInfoReturnable<Boolean> cir) {
        World w = (World) (Object) this;
        if (CadeadoMod.protegido(w, pos)) cir.setReturnValue(false);
    }
}
