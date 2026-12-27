package me.perch.elevator.utils;

import me.perch.elevator.Variables;

import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.entity.Player;

public final class ActionbarUtil {

   private static final LegacyComponentSerializer HEX_SERIALIZER =
           LegacyComponentSerializer.builder().character('&').hexColors().build();

   public static void sendActionbar(Player player, String message) {
      Variables variables = Variables.getInstance();
      if (!variables.isAbEnabled() || message == null || message.isEmpty()) return;

      player.sendActionBar(HEX_SERIALIZER.deserialize(message.replace('§', '&')));
   }
}