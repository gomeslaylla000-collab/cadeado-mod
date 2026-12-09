package com.cadeado.mixin;

import com.cadeado.CadeadoMod;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.entity.Entity;
import net.minecraft.item.ItemStack;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

/**
 * Blocos protegidos não soltam itens. Evita duplicação: ex. folhas que "apodrecem" dropam o item
 * e depois tentam remover o bloco (que a trava impede), repetindo para sempre.
 */
@Mixin(Block.class)
public abstract class BlockMixin {

    @Inject(method = "getDroppedStacks(Lnet/minecraft/block/BlockState;Lnet/minecraft/server/world/ServerWorld;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/entity/BlockEntity;)Ljava/util/List;",
            at = @At("HEAD"), cancellable = true)
    private static void cadeado$drops4(BlockState s, ServerWorld w, BlockPos p, BlockEntity be,
                                       CallbackInfoReturnable<List<ItemStack>> cir) {
        if (CadeadoMod.protegido(w, p)) cir.setReturnValue(List.of());
    }

    @Inject(method = "getDroppedStacks(Lnet/minecraft/block/BlockState;Lnet/minecraft/server/world/ServerWorld;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/entity/BlockEntity;Lnet/minecraft/entity/Entity;Lnet/minecraft/item/ItemStack;)Ljava/util/List;",
            at = @At("HEAD"), cancellable = true)
    private static void cadeado$drops6(BlockState s, ServerWorld w, BlockPos p, BlockEntity be, Entity e,
                                       ItemStack tool, CallbackInfoReturnable<List<ItemStack>> cir) {
        if (CadeadoMod.protegido(w, p)) cir.setReturnValue(List.of());
    }
}
