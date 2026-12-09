package com.cadeado;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.NbtComponent;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.BlockItem;
import net.minecraft.item.BucketItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemUsageContext;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.server.MinecraftServer;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Identifier;
import net.minecraft.util.WorldSavePath;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.World;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

public class CadeadoMod implements ModInitializer {
    public static final String ID = "cadeado";
    public static Item CADEADO, CHAVE;

    // Área travada: parede de 1 bloco no plano YZ (X fixo)
    static class Trava {
        int id; String dim; int x, minY, maxY, minZ, maxZ;

        boolean contem(World w, BlockPos p) {
            // checa as coordenadas primeiro (barato) e a dimensão por último
            return p.getX() == x && p.getY() >= minY && p.getY() <= maxY
                && p.getZ() >= minZ && p.getZ() <= maxZ
                && dim.equals(dimDe(w));
        }

        // a caixa [c-r, c+r] encosta nesta trava?
        boolean tocaCaixa(String d, BlockPos c, int r) {
            return dim.equals(d)
                && Math.abs(c.getX() - x) <= r
                && c.getY() + r >= minY && c.getY() - r <= maxY
                && c.getZ() + r >= minZ && c.getZ() - r <= maxZ;
        }

        boolean sobrepoe(Trava o) {
            return dim.equals(o.dim) && x == o.x
                && minY <= o.maxY && maxY >= o.minY
                && minZ <= o.maxZ && maxZ >= o.minZ;
        }
    }

    static class Ponto {
        final String dim; final BlockPos pos;
        Ponto(String dim, BlockPos pos) { this.dim = dim; this.pos = pos; }
    }

    public static List<Trava> travas = new ArrayList<>();
    static final Map<UUID, Ponto> primeiroPonto = new HashMap<>();
    static final Gson GSON = new Gson();

    // Posições que um jogador COM A CHAVE está mexendo neste tick (liberadas só até o fim do tick)
    static final Set<Long> liberado = new HashSet<>();

    @Override
    public void onInitialize() {
        CADEADO = Registry.register(Registries.ITEM, Identifier.of(ID, "cadeado"),
            new CadeadoItem(new Item.Settings().maxCount(16)));
        CHAVE = Registry.register(Registries.ITEM, Identifier.of(ID, "chave"),
            new Item(new Item.Settings().maxCount(1)));

        ServerLifecycleEvents.SERVER_STARTED.register(this::carregar);
        ServerTickEvents.END_SERVER_TICK.register(s -> liberado.clear());

        // Quebrar bloco na área travada: só com a chave
        PlayerBlockBreakEvents.BEFORE.register((w, p, pos, state, be) -> {
            Trava t = achar(w, pos);
            if (t == null) return true;
            if (!temChave(p, t.id)) return false;
            liberar(pos);
            return true;
        });

        // Usar/colocar bloco na área travada: só com a chave
        UseBlockCallback.EVENT.register((p, w, hand, hit) -> {
            if (w.isClient()) return ActionResult.PASS;
            ItemStack s = p.getStackInHand(hand);
            BlockPos alvo = hit.getBlockPos();
            Trava t = achar(w, alvo);

            // Agachar + clique com a chave certa remove a trava
            if (t != null && s.isOf(CHAVE) && idDaChave(s) == t.id && p.isSneaking()) {
                travas.remove(t);
                salvar(w.getServer());
                p.sendMessage(Text.literal("Trava removida."), true);
                return ActionResult.SUCCESS;
            }
            if (s.isOf(CADEADO)) return ActionResult.PASS;

            if (t != null) {
                if (!temChave(p, t.id)) {
                    p.sendMessage(Text.literal("Trancado. Você precisa da chave."), true);
                    return ActionResult.FAIL;
                }
                liberar(alvo);
            }

            BlockPos vizinho = alvo.offset(hit.getSide());
            Trava t2 = achar(w, vizinho);
            if (t2 != null && (s.getItem() instanceof BlockItem || s.getItem() instanceof BucketItem)) {
                if (!temChave(p, t2.id)) {
                    p.sendMessage(Text.literal("Trancado. Você precisa da chave."), true);
                    return ActionResult.FAIL;
                }
                liberar(vizinho);
            }
            return ActionResult.PASS;
        });
    }

    // ---------- Item Cadeado ----------
    static class CadeadoItem extends Item {
        CadeadoItem(Settings s) { super(s); }

        @Override
        public ActionResult useOnBlock(ItemUsageContext ctx) {
            World w = ctx.getWorld();
            if (w.isClient()) return ActionResult.SUCCESS;
            PlayerEntity p = ctx.getPlayer();
            BlockPos pos = ctx.getBlockPos();
            String dim = dimDe(w);
            Ponto a = primeiroPonto.remove(p.getUuid());

            if (a == null || !a.dim.equals(dim)) {
                primeiroPonto.put(p.getUuid(), new Ponto(dim, pos));
                p.sendMessage(Text.literal("Ponto 1 definido. Clique no ponto oposto."), true);
                return ActionResult.SUCCESS;
            }

            Trava t = new Trava();
            t.id = proximoId();
            t.dim = dim;
            t.x = a.pos.getX(); // plano YZ: o X do ponto 1 vale para toda a parede
            t.minY = Math.min(a.pos.getY(), pos.getY()); t.maxY = Math.max(a.pos.getY(), pos.getY());
            t.minZ = Math.min(a.pos.getZ(), pos.getZ()); t.maxZ = Math.max(a.pos.getZ(), pos.getZ());

            // Como a trava agora é indestrutível, não deixa sobrepor uma área já travada
            for (Trava o : travas) {
                if (o.sobrepoe(t)) {
                    p.sendMessage(Text.literal("Essa área encosta em uma área já trancada."), true);
                    return ActionResult.FAIL;
                }
            }

            travas.add(t);
            salvar(w.getServer());

            ctx.getStack().decrement(1);
            ItemStack chave = new ItemStack(CHAVE);
            NbtCompound n = new NbtCompound();
            n.putInt("trava", t.id);
            chave.set(DataComponentTypes.CUSTOM_DATA, NbtComponent.of(n));
            p.getInventory().offerOrDrop(chave);

            p.sendMessage(Text.literal("Área trancada e indestrutível! Você recebeu a chave #" + t.id), true);
            return ActionResult.SUCCESS;
        }
    }

    // ---------- API usada pelos Mixins ----------

    /** true se o bloco está numa área travada e ninguém com a chave está mexendo nele agora. */
    public static boolean protegido(World w, BlockPos pos) {
        if (travas.isEmpty() || w.isClient()) return false;
        if (liberado.contains(pos.asLong())) return false;
        return achar(w, pos) != null;
    }

    /** true se existe área travada a até r blocos de distância de c. */
    public static boolean perto(World w, BlockPos c, int r) {
        if (travas.isEmpty() || w.isClient()) return false;
        String d = dimDe(w);
        for (Trava t : travas) if (t.tocaCaixa(d, c, r)) return true;
        return false;
    }

    // ---------- Auxiliares ----------
    static void liberar(BlockPos pos) {
        liberado.add(pos.asLong());
        for (Direction d : Direction.values()) liberado.add(pos.offset(d).asLong());
    }

    static String dimDe(World w) { return w.getRegistryKey().getValue().toString(); }

    static Trava achar(World w, BlockPos pos) {
        for (Trava t : travas) if (t.contem(w, pos)) return t;
        return null;
    }

    static int idDaChave(ItemStack s) {
        NbtComponent c = s.get(DataComponentTypes.CUSTOM_DATA);
        return c == null ? -1 : c.copyNbt().getInt("trava");
    }

    static boolean temChave(PlayerEntity p, int id) {
        for (int i = 0; i < p.getInventory().size(); i++) {
            ItemStack s = p.getInventory().getStack(i);
            if (s.isOf(CHAVE) && idDaChave(s) == id) return true;
        }
        return false;
    }

    static int proximoId() {
        int max = 0;
        for (Trava t : travas) max = Math.max(max, t.id);
        return max + 1;
    }

    static Path arquivo(MinecraftServer s) {
        return s.getSavePath(WorldSavePath.ROOT).resolve("cadeado_travas.json");
    }

    static void salvar(MinecraftServer s) {
        try { Files.writeString(arquivo(s), GSON.toJson(travas)); } catch (Exception e) { e.printStackTrace(); }
    }

    void carregar(MinecraftServer s) {
        travas = new ArrayList<>(); // não vazar travas de outro mundo
        primeiroPonto.clear();
        try {
            Path f = arquivo(s);
            if (Files.exists(f)) {
                List<Trava> l = GSON.fromJson(Files.readString(f), new TypeToken<List<Trava>>(){}.getType());
                if (l != null) travas = l;
            }
        } catch (Exception e) { e.printStackTrace(); }
    }
}
