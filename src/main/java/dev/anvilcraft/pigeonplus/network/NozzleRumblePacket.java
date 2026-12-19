package dev.anvilcraft.pigeonplus.network;

import dev.anvilcraft.lib.v2.network.packet.IClientboundPacket;
import dev.anvilcraft.lib.v2.network.packet.IPacket;
import dev.anvilcraft.pigeonplus.AnvilCraftPigeonPlus;
import dev.anvilcraft.pigeonplus.client.sound.DistantNozzleSound;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

/** 远处的听者可能没有加载喷管所在区块，声音只需要喷口位置和起喷标记。 */
public record NozzleRumblePacket(BlockPos outlet, boolean launch) implements IClientboundPacket {
    public static final Type<NozzleRumblePacket> TYPE = IPacket.type(AnvilCraftPigeonPlus.of("nozzle_rumble"));
    public static final StreamCodec<RegistryFriendlyByteBuf, NozzleRumblePacket> STREAM_CODEC = StreamCodec.composite(
        BlockPos.STREAM_CODEC, NozzleRumblePacket::outlet,
        ByteBufCodecs.BOOL, NozzleRumblePacket::launch,
        NozzleRumblePacket::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    @Override
    @OnlyIn(Dist.CLIENT)
    public void handleOnClient(Player player) {
        DistantNozzleSound.emit(outlet, launch);
    }
}
