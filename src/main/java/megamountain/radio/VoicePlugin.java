package megamountain.radio;

import de.maxhenkel.voicechat.api.ForgeVoicechatPlugin;
import de.maxhenkel.voicechat.api.VoicechatApi;
import de.maxhenkel.voicechat.api.VoicechatConnection;
import de.maxhenkel.voicechat.api.VoicechatPlugin;
import de.maxhenkel.voicechat.api.VoicechatServerApi;
import de.maxhenkel.voicechat.api.VolumeCategory;
import de.maxhenkel.voicechat.api.audiochannel.AudioPlayer;
import de.maxhenkel.voicechat.api.audiochannel.StaticAudioChannel;
import de.maxhenkel.voicechat.api.events.EventRegistration;
import de.maxhenkel.voicechat.api.events.MicrophonePacketEvent;
import de.maxhenkel.voicechat.api.events.PlayerDisconnectedEvent;
import de.maxhenkel.voicechat.api.events.VoicechatServerStartedEvent;
import de.maxhenkel.voicechat.api.events.VoicechatServerStoppedEvent;
import de.maxhenkel.voicechat.api.opus.OpusDecoder;
import de.maxhenkel.voicechat.api.opus.OpusEncoder;
import de.maxhenkel.voicechat.api.packets.MicrophonePacket;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import megamountain.Radio;
import net.minecraft.server.level.ServerPlayer;

/**
 * Carries walkie-talkie voices over Simple Voice Chat. Loaded by Simple Voice Chat itself, so nothing here is touched
 * when that mod is absent. The microphone of whoever is keyed is decoded, put through the set (see Dsp) once per
 * listener, since each hears it at their own signal strength, and sent on beside the normal proximity voice.
 */
@ForgeVoicechatPlugin
public final class VoicePlugin implements VoicechatPlugin, Radio.Voice {
   private static final String CATEGORY = "mm_walkie";
   private final Map<UUID, Stream> streams = new ConcurrentHashMap<>();
   private volatile VoicechatServerApi server;

   /** One keyed voice: its decoder, and an encoder and a radio per listener. */
   private static final class Stream {
      final UUID channel;
      OpusDecoder decoder;
      final Map<UUID, Leg> legs = new HashMap<>();

      Stream(UUID talker) {
         this.channel = UUID.nameUUIDFromBytes(("megamountain:walkie:" + talker).getBytes(StandardCharsets.UTF_8));
      }

      synchronized void close() {
         if (this.decoder != null) {
            this.decoder.close();
            this.decoder = null;
         }

         for (Leg leg : this.legs.values()) {
            leg.encoder.close();
         }

         this.legs.clear();
      }
   }

   private static final class Leg {
      OpusEncoder encoder;
      final Dsp.State radio = new Dsp.State();
   }

   @Override
   public String getPluginId() {
      return "megamountain";
   }

   @Override
   public void initialize(VoicechatApi api) {
   }

   @Override
   public void registerEvents(EventRegistration registration) {
      registration.registerEvent(VoicechatServerStartedEvent.class, this::onStarted);
      registration.registerEvent(VoicechatServerStoppedEvent.class, this::onStopped);
      registration.registerEvent(MicrophonePacketEvent.class, this::onMicrophone);
      registration.registerEvent(PlayerDisconnectedEvent.class, event -> this.drop(event.getPlayerUuid()));
   }

   private void onStarted(VoicechatServerStartedEvent event) {
      VoicechatServerApi api = event.getVoicechat();
      VolumeCategory category = api.volumeCategoryBuilder()
         .setId(CATEGORY)
         .setName("Walkie-talkie")
         .setDescription("Voices heard over Mega Mountains walkie-talkies")
         .build();
      api.registerVolumeCategory(category);
      this.server = api;
      Radio.voice = this;
   }

   private void onStopped(VoicechatServerStoppedEvent event) {
      Radio.voice = null;
      this.server = null;
      this.streams.values().forEach(Stream::close);
      this.streams.clear();
   }

   private void drop(UUID talker) {
      Stream s = this.streams.remove(talker);
      if (s != null) {
         s.close();
      }
   }

   private void onMicrophone(MicrophonePacketEvent event) {
      VoicechatServerApi api = this.server;
      VoicechatConnection from = event.getSenderConnection();
      if (api != null && from != null) {
         UUID talker = from.getPlayer().getUuid();
         Radio.Link[] links = Radio.routes.get(talker);
         if (links == null) {
            this.drop(talker);
         } else {
            Stream s = this.streams.computeIfAbsent(talker, Stream::new);
            synchronized (s) {
               this.relay(api, event.getPacket(), s, links);
            }
         }
      }
   }

   private void relay(VoicechatServerApi api, MicrophonePacket packet, Stream s, Radio.Link[] links) {
      byte[] data = packet.getOpusEncodedData();
      short[] pcm = null;
      if (data.length > 0) {
         if (s.decoder == null || s.decoder.isClosed()) {
            s.decoder = api.createDecoder();
         }

         pcm = s.decoder.decode(data);
      } else if (s.decoder != null) {
         // an empty frame ends a stretch of speech
         s.decoder.resetState();
      }

      for (Radio.Link link : links) {
         VoicechatConnection to = api.getConnectionOf(link.to());
         if (to != null && to.isConnected()) {
            Leg leg = s.legs.computeIfAbsent(link.to(), k -> new Leg());
            if (leg.encoder == null || leg.encoder.isClosed()) {
               leg.encoder = api.createEncoder();
            }

            byte[] out = data;
            if (pcm != null) {
               out = leg.encoder.encode(Dsp.process(pcm, link.quality(), leg.radio));
            } else {
               leg.encoder.resetState();
            }

            if (link.speaker()) {
               api.sendLocationalSoundPacketTo(
                  to,
                  packet.locationalSoundPacketBuilder()
                     .channelId(s.channel)
                     .opusEncodedData(out)
                     .category(CATEGORY)
                     .position(api.createPosition(link.x(), link.y(), link.z()))
                     .distance(8.0F)
                     .build()
               );
            } else {
               api.sendStaticSoundPacketTo(to, packet.staticSoundPacketBuilder().channelId(s.channel).opusEncodedData(out).category(CATEGORY).build());
            }
         }
      }
   }

   @Override
   public void tone(ServerPlayer to, int tone) {
      VoicechatServerApi api = this.server;
      if (api != null) {
         VoicechatConnection connection = api.getConnectionOf(to.getUUID());
         if (connection != null && connection.isConnected()) {
            StaticAudioChannel channel = api.createStaticAudioChannel(UUID.randomUUID(), api.fromServerLevel(to.serverLevel()), connection);
            if (channel != null) {
               channel.setCategory(CATEGORY);
               OpusEncoder encoder = api.createEncoder();
               AudioPlayer player = api.createAudioPlayer(channel, encoder, Dsp.tone(tone));
               player.setOnStopped(() -> {
                  if (!encoder.isClosed()) {
                     encoder.close();
                  }
               });
               player.startPlaying();
            }
         }
      }
   }
}
