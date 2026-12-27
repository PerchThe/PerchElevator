package me.perch.elevator;

import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import me.perch.elevator.commands.CommandPerchElevator;
import me.perch.elevator.elevator.ElevationHandler;
import me.perch.elevator.elevator.ElevatorBossBar;
import me.perch.elevator.files.MessagesFile;
import org.bukkit.plugin.java.JavaPlugin;

public class ElevatorPlugin extends JavaPlugin {

   @SuppressWarnings("UnstableApiUsage")
   @Override
   public void onLoad() {
      this.getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS,
              event -> event.registrar().register(
                      new CommandPerchElevator().constructCommand(),
                      "EvergreenElevator Command",
                      java.util.List.of("evergreenelevator")
              )
      );
   }

   private void migrateLegacyDataFolder(String legacyName) {
      java.io.File oldDir = new java.io.File(getDataFolder().getParentFile(), legacyName);
      java.io.File newDir = getDataFolder();
      if (!oldDir.isDirectory()) return;
      if (!newDir.exists()) newDir.mkdirs();
      int copied = 0;
      try (java.util.stream.Stream<java.nio.file.Path> stream = java.nio.file.Files.walk(oldDir.toPath())) {
         for (java.nio.file.Path src : stream.toList()) {
            java.nio.file.Path rel = oldDir.toPath().relativize(src);
            if (rel.toString().isEmpty()) continue;
            String name = src.getFileName().toString().toLowerCase(java.util.Locale.ROOT);
            if (name.endsWith(".tar.gz") || name.endsWith(".zip")) continue;
            java.nio.file.Path dst = newDir.toPath().resolve(rel);
            if (java.nio.file.Files.isDirectory(src)) {
               if (!java.nio.file.Files.exists(dst)) java.nio.file.Files.createDirectories(dst);
            } else if (!java.nio.file.Files.exists(dst)) {
               if (dst.getParent() != null) java.nio.file.Files.createDirectories(dst.getParent());
               java.nio.file.Files.copy(src, dst);
               copied++;
            }
         }
      } catch (java.io.IOException e) {
         getLogger().warning("Failed migrating data from " + legacyName + ": " + e.getMessage());
      }
      if (copied > 0) {
         getLogger().info("Migrated " + copied + " file(s) from " + legacyName + " to " + getName() + ".");
      }
   }

   public void onEnable() {
      migrateLegacyDataFolder("PerchElevator");
      MessagesFile.getInstance();
      this.getServer().getPluginManager().registerEvents(new Events(this), this);
      this.getServer().getPluginManager().registerEvents(new ElevationHandler(), this);
      this.saveDefaultConfig();
      Variables.getInstance().loadVariables();
   }

   public void onDisable() {
      PlayerData.getPLAYER_DATA_MAP().values().forEach((playerData) -> {
         playerData.getElevatorBossBar().ifPresent(ElevatorBossBar::hide);
      });
   }
}