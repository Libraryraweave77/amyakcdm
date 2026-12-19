package megamountain;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class Net {
   private Net() {
   }

   private static <T extends CustomPacketPayload> Type<T> key(String name) {
      return new Type<>(ResourceLocation.fromNamespaceAndPath("megamountain", name));
   }

   public static void register(RegisterPayloadHandlersEvent event) {
      PayloadRegistrar r = event.registrar("11");
      r.playToClient(Net.SkySync.TYPE, Net.SkySync.CODEC, (payload, ctx) -> megamountain.atmos.Air.apply(payload.sky()));
      r.playToClient(Net.MountainSync.TYPE, Net.MountainSync.CODEC, (payload, ctx) -> ClientState.apply(payload));
      r.playToClient(Net.Vitals.TYPE, Net.Vitals.CODEC, (payload, ctx) -> ClientState.apply(payload));
      r.playToClient(Net.Cue.TYPE, Net.Cue.CODEC, (payload, ctx) -> ClientState.apply(payload));
      r.playToClient(Net.GripSync.TYPE, Net.GripSync.CODEC, (payload, ctx) -> ClientState.apply(payload, ctx.player().getId()));
      r.playToServer(Net.Grip.TYPE, Net.Grip.CODEC, (payload, ctx) -> MountainEvents.grip(ctx.player(), payload));
      r.playToClient(Net.Belay.TYPE, Net.Belay.CODEC, (payload, ctx) -> ClientState.apply(payload));
      r.playToClient(Net.HoldBroke.TYPE, Net.HoldBroke.CODEC, (payload, ctx) -> ClientState.apply(payload));
      r.playToClient(Net.Pack.TYPE, Net.Pack.CODEC, (payload, ctx) -> ClientState.apply(payload));
      r.playToServer(Net.Catch.TYPE, Net.Catch.CODEC, (payload, ctx) -> megamountain.Belay.caught(ctx.player(), payload));
      r.playToClient(Net.Slide.TYPE, Net.Slide.CODEC, (payload, ctx) -> ClientState.apply(payload, ctx.player()));
      r.playToServer(Net.SlideReport.TYPE, Net.SlideReport.CODEC, (payload, ctx) -> Falls.report(ctx.player(), payload));
      r.playToClient(Net.Injuries.TYPE, Net.Injuries.CODEC, (payload, ctx) -> ClientState.apply(payload));
      r.playToClient(Net.Tumble.TYPE, Net.Tumble.CODEC, (payload, ctx) -> ClientState.apply(payload));
      r.playToClient(Net.Radio.TYPE, Net.Radio.CODEC, (payload, ctx) -> ClientState.apply(payload));
      r.playToClient(Net.Team.TYPE, Net.Team.CODEC, (payload, ctx) -> ClientState.apply(payload));
      r.playToClient(Net.Lifted.TYPE, Net.Lifted.CODEC, (payload, ctx) -> ClientState.apply(payload));
      r.playToServer(Net.Ping.TYPE, Net.Ping.CODEC, (payload, ctx) -> Hand.ping(ctx.player(), payload));
      r.playToClient(Net.Pinged.TYPE, Net.Pinged.CODEC, (payload, ctx) -> Hand.apply(payload));
      r.playToServer(Net.HandAsk.TYPE, Net.HandAsk.CODEC, (payload, ctx) -> Hand.ask(ctx.player(), payload));
      r.playToClient(Net.HandSync.TYPE, Net.HandSync.CODEC, (payload, ctx) -> Hand.apply(payload, ctx.player()));
   }

   public static record Belay(int entity, List<BlockPos> chain) implements CustomPacketPayload {
      public static final Type<Net.Belay> TYPE = Net.key("belay");
      public static final StreamCodec<RegistryFriendlyByteBuf, Net.Belay> CODEC = StreamCodec.of((buf, p) -> {
         buf.writeVarInt(p.entity);
         buf.writeCollection(p.chain, (b, pos) -> b.writeBlockPos(pos));
      }, buf -> new Net.Belay(buf.readVarInt(), buf.readList(b -> b.readBlockPos())));

      @Override
      public Type<Net.Belay> type() {
         return TYPE;
      }
   }

   public static record Catch(float speed) implements CustomPacketPayload {
      public static final Type<Net.Catch> TYPE = Net.key("catch");
      public static final StreamCodec<RegistryFriendlyByteBuf, Net.Catch> CODEC = StreamCodec.of(
         (buf, p) -> buf.writeFloat(p.speed), buf -> new Net.Catch(buf.readFloat())
      );

      @Override
      public Type<Net.Catch> type() {
         return TYPE;
      }
   }

   public static record Cue(int kind, float dx, float dz) implements CustomPacketPayload {
      public static final int AVALANCHE_WARNING = 0;
      public static final int AVALANCHE = 1;
      public static final int ROCKFALL = 2;
      public static final int COLLAPSE = 3;
      public static final Type<Net.Cue> TYPE = Net.key("cue");
      public static final StreamCodec<RegistryFriendlyByteBuf, Net.Cue> CODEC = StreamCodec.of((buf, p) -> {
         buf.writeByte(p.kind);
         buf.writeFloat(p.dx);
         buf.writeFloat(p.dz);
      }, buf -> new Net.Cue(buf.readByte(), buf.readFloat(), buf.readFloat()));

      @Override
      public Type<Net.Cue> type() {
         return TYPE;
      }
   }

   public static record Grip(int arm, Anchor anchor) implements CustomPacketPayload {
      public static final Type<Net.Grip> TYPE = Net.key("grip");
      public static final StreamCodec<RegistryFriendlyByteBuf, Net.Grip> CODEC = StreamCodec.of((buf, p) -> {
         buf.writeByte(p.arm);
         Anchor.write(buf, p.anchor);
      }, buf -> new Net.Grip(buf.readByte() & 1, Anchor.read(buf)));

      @Override
      public Type<Net.Grip> type() {
         return TYPE;
      }
   }

   public static record GripSync(int entity, Anchor left, Anchor right) implements CustomPacketPayload {
      public static final Type<Net.GripSync> TYPE = Net.key("grip_sync");
      public static final StreamCodec<RegistryFriendlyByteBuf, Net.GripSync> CODEC = StreamCodec.of((buf, p) -> {
         buf.writeVarInt(p.entity);
         Anchor.write(buf, p.left);
         Anchor.write(buf, p.right);
      }, buf -> new Net.GripSync(buf.readVarInt(), Anchor.read(buf), Anchor.read(buf)));

      @Override
      public Type<Net.GripSync> type() {
         return TYPE;
      }
   }

   public static record HandAsk(int action, int other) implements CustomPacketPayload {
      public static final int OFFER = 0;
      public static final int GRAB = 1;
      public static final Type<Net.HandAsk> TYPE = Net.key("hand_ask");
      public static final StreamCodec<RegistryFriendlyByteBuf, Net.HandAsk> CODEC = StreamCodec.of((buf, p) -> {
         buf.writeByte(p.action);
         buf.writeVarInt(p.other);
      }, buf -> new Net.HandAsk(buf.readByte(), buf.readVarInt()));

      @Override
      public Type<Net.HandAsk> type() {
         return TYPE;
      }
   }

   public static record HandSync(int entity, int state, int other, double x, double y, double z, int ticks) implements CustomPacketPayload {
      public static final Type<Net.HandSync> TYPE = Net.key("hand_sync");
      public static final StreamCodec<RegistryFriendlyByteBuf, Net.HandSync> CODEC = StreamCodec.of((buf, p) -> {
         buf.writeVarInt(p.entity);
         buf.writeByte(p.state);
         buf.writeVarInt(p.other);
         buf.writeDouble(p.x);
         buf.writeDouble(p.y);
         buf.writeDouble(p.z);
         buf.writeVarInt(p.ticks);
      }, buf -> new Net.HandSync(buf.readVarInt(), buf.readByte(), buf.readVarInt(), buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readVarInt()));

      @Override
      public Type<Net.HandSync> type() {
         return TYPE;
      }
   }

   public static record HoldBroke(Anchor anchor) implements CustomPacketPayload {
      public static final Type<Net.HoldBroke> TYPE = Net.key("hold_broke");
      public static final StreamCodec<RegistryFriendlyByteBuf, Net.HoldBroke> CODEC = StreamCodec.of(
         (buf, p) -> Anchor.write(buf, p.anchor), buf -> new Net.HoldBroke(Anchor.read(buf))
      );

      @Override
      public Type<Net.HoldBroke> type() {
         return TYPE;
      }
   }

   public static record Injuries(int[] left, int grades, int treated, int bleed) implements CustomPacketPayload {
      public static final Type<Net.Injuries> TYPE = Net.key("injuries");
      public static final StreamCodec<RegistryFriendlyByteBuf, Net.Injuries> CODEC = StreamCodec.of((buf, p) -> {
         buf.writeVarIntArray(p.left);
         buf.writeVarInt(p.grades);
         buf.writeVarInt(p.treated);
         buf.writeVarInt(p.bleed);
      }, buf -> new Net.Injuries(buf.readVarIntArray(megamountain.Injuries.PARTS), buf.readVarInt(), buf.readVarInt(), buf.readVarInt()));

      @Override
      public Type<Net.Injuries> type() {
         return TYPE;
      }
   }

   /** The server saw the faller strike the wall: so many ticks out of control. */
   public static record Tumble(int ticks) implements CustomPacketPayload {
      public static final Type<Net.Tumble> TYPE = Net.key("tumble");
      public static final StreamCodec<RegistryFriendlyByteBuf, Net.Tumble> CODEC = StreamCodec.of(
         (buf, p) -> buf.writeVarInt(p.ticks), buf -> new Net.Tumble(buf.readVarInt())
      );

      @Override
      public Type<Net.Tumble> type() {
         return TYPE;
      }
   }

   /** What the walkie-talkie is doing: state (see Radio), channel, signal 0..100, and who is heard. */
   public static record Radio(int state, int channel, int signal, String from) implements CustomPacketPayload {
      public static final Type<Net.Radio> TYPE = Net.key("radio");
      public static final StreamCodec<RegistryFriendlyByteBuf, Net.Radio> CODEC = StreamCodec.of((buf, p) -> {
         buf.writeVarInt(p.state);
         buf.writeVarInt(p.channel);
         buf.writeVarInt(p.signal);
         buf.writeUtf(p.from, 64);
      }, buf -> new Net.Radio(buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readUtf(64)));

      @Override
      public Type<Net.Radio> type() {
         return TYPE;
      }
   }

   public static record Lifted() implements CustomPacketPayload {
      public static final Type<Net.Lifted> TYPE = Net.key("lifted");
      public static final StreamCodec<RegistryFriendlyByteBuf, Net.Lifted> CODEC = StreamCodec.unit(new Net.Lifted());

      @Override
      public Type<Net.Lifted> type() {
         return TYPE;
      }
   }

   public static record SkySync(megamountain.atmos.Sky sky) implements CustomPacketPayload {
      public static final Type<Net.SkySync> TYPE = Net.key("sky_sync");
      public static final StreamCodec<RegistryFriendlyByteBuf, Net.SkySync> CODEC = StreamCodec.of(
         (buf, p) -> p.sky.write(buf), buf -> new Net.SkySync(megamountain.atmos.Sky.read(buf))
      );

      @Override
      public Type<Net.SkySync> type() {
         return TYPE;
      }
   }

   public static record MountainSync(boolean on, int weather, float windAngle, int zone, int peakY, int risk, boolean sheltered, int accOk)
      implements CustomPacketPayload {
      public static final Type<Net.MountainSync> TYPE = Net.key("mountain_sync");
      public static final StreamCodec<RegistryFriendlyByteBuf, Net.MountainSync> CODEC = StreamCodec.of(
         (buf, p) -> {
            buf.writeBoolean(p.on);
            buf.writeByte(p.weather);
            buf.writeFloat(p.windAngle);
            buf.writeByte(p.zone);
            buf.writeVarInt(p.peakY);
            buf.writeByte(p.risk);
            buf.writeBoolean(p.sheltered);
            buf.writeVarInt(p.accOk);
         },
         buf -> new Net.MountainSync(
               buf.readBoolean(), buf.readByte(), buf.readFloat(), buf.readByte(), buf.readVarInt(), buf.readByte(), buf.readBoolean(), buf.readVarInt()
            )
      );
      public static final Net.MountainSync OFF = new Net.MountainSync(false, 0, 0.0F, 0, 0, 0, false, 0);

      @Override
      public Type<Net.MountainSync> type() {
         return TYPE;
      }
   }

   public static record Pack(int entity, boolean on) implements CustomPacketPayload {
      public static final Type<Net.Pack> TYPE = Net.key("pack");
      public static final StreamCodec<RegistryFriendlyByteBuf, Net.Pack> CODEC = StreamCodec.of((buf, p) -> {
         buf.writeVarInt(p.entity);
         buf.writeBoolean(p.on);
      }, buf -> new Net.Pack(buf.readVarInt(), buf.readBoolean()));

      @Override
      public Type<Net.Pack> type() {
         return TYPE;
      }
   }

   public static record Ping(double x, double y, double z, int kind) implements CustomPacketPayload {
      public static final Type<Net.Ping> TYPE = Net.key("ping");
      public static final StreamCodec<RegistryFriendlyByteBuf, Net.Ping> CODEC = StreamCodec.of((buf, p) -> {
         buf.writeDouble(p.x);
         buf.writeDouble(p.y);
         buf.writeDouble(p.z);
         buf.writeByte(p.kind);
      }, buf -> new Net.Ping(buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readByte() & 1));

      @Override
      public Type<Net.Ping> type() {
         return TYPE;
      }
   }

   public static record Pinged(int entity, String name, double x, double y, double z, int kind) implements CustomPacketPayload {
      public static final Type<Net.Pinged> TYPE = Net.key("pinged");
      public static final StreamCodec<RegistryFriendlyByteBuf, Net.Pinged> CODEC = StreamCodec.of((buf, p) -> {
         buf.writeVarInt(p.entity);
         buf.writeUtf(p.name, 64);
         buf.writeDouble(p.x);
         buf.writeDouble(p.y);
         buf.writeDouble(p.z);
         buf.writeByte(p.kind);
      }, buf -> new Net.Pinged(buf.readVarInt(), buf.readUtf(64), buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readByte() & 1));

      @Override
      public Type<Net.Pinged> type() {
         return TYPE;
      }
   }

   public static record Slide(int entity, boolean on, float vx, float vz) implements CustomPacketPayload {
      public static final Type<Net.Slide> TYPE = Net.key("slide");
      public static final StreamCodec<RegistryFriendlyByteBuf, Net.Slide> CODEC = StreamCodec.of((buf, p) -> {
         buf.writeVarInt(p.entity);
         buf.writeBoolean(p.on);
         buf.writeFloat(p.vx);
         buf.writeFloat(p.vz);
      }, buf -> new Net.Slide(buf.readVarInt(), buf.readBoolean(), buf.readFloat(), buf.readFloat()));

      @Override
      public Type<Net.Slide> type() {
         return TYPE;
      }
   }

   public static record SlideReport(int state, float value, boolean arrest) implements CustomPacketPayload {
      public static final Type<Net.SlideReport> TYPE = Net.key("slide_report");
      public static final StreamCodec<RegistryFriendlyByteBuf, Net.SlideReport> CODEC = StreamCodec.of((buf, p) -> {
         buf.writeByte(p.state);
         buf.writeFloat(p.value);
         buf.writeBoolean(p.arrest);
      }, buf -> new Net.SlideReport(buf.readByte(), buf.readFloat(), buf.readBoolean()));

      @Override
      public Type<Net.SlideReport> type() {
         return TYPE;
      }
   }

   public static record Team(int entity, int partner) implements CustomPacketPayload {
      public static final Type<Net.Team> TYPE = Net.key("team");
      public static final StreamCodec<RegistryFriendlyByteBuf, Net.Team> CODEC = StreamCodec.of((buf, p) -> {
         buf.writeVarInt(p.entity);
         buf.writeVarInt(p.partner);
      }, buf -> new Net.Team(buf.readVarInt(), buf.readVarInt()));

      @Override
      public Type<Net.Team> type() {
         return TYPE;
      }
   }

   public static record Vitals(float stamina, boolean exhausted, int resting, float cap, float water, float load, float limit) implements CustomPacketPayload {
      public static final Type<Net.Vitals> TYPE = Net.key("vitals");
      public static final StreamCodec<RegistryFriendlyByteBuf, Net.Vitals> CODEC = StreamCodec.of((buf, p) -> {
         buf.writeFloat(p.stamina);
         buf.writeBoolean(p.exhausted);
         buf.writeByte(p.resting);
         buf.writeFloat(p.cap);
         buf.writeFloat(p.water);
         buf.writeFloat(p.load);
         buf.writeFloat(p.limit);
      }, buf -> new Net.Vitals(buf.readFloat(), buf.readBoolean(), buf.readByte(), buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat()));

      @Override
      public Type<Net.Vitals> type() {
         return TYPE;
      }
   }
}
