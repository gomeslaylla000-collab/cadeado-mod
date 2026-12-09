package com.cadeado.mixin;

import com.cadeado.CadeadoMod;
import net.minecraft.block.BlockState;
import net.minecraft.block.PistonBlock;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Pistões não empurram/puxam blocos de dentro da área, nem empurram blocos para dentro dela. */
@Mixin(PistonBlock.class)
public abstract class PistonBlockMixin {
    @Inject(method = "isMovable", at = @At("HEAD"), cancellable = true)
    private static void cadeado$isMovable(BlockState state, World world, BlockPos pos, Direction dir,
                                          boolean canBreak, Direction pistonDir,
                                          CallbackInfoReturnable<Boolean> cir) {
        if (CadeadoMod.protegido(world, pos) || CadeadoMod.protegido(world, pos.offset(dir))) {
            cir.setReturnValue(false);
        }
    }
}
