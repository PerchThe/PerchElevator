package me.perch.elevator;

import me.perch.elevator.elevator.CombinationCheck;
import me.perch.elevator.elevator.CombinationData;
import me.perch.elevator.elevator.Cooldown;
import me.perch.elevator.elevator.Elevator;
import me.perch.elevator.elevator.ElevatorBossBar;
import me.perch.elevator.elevator.ElevatorCheck;
import me.perch.elevator.elevator.ElevatorType;
import me.perch.elevator.files.MessagesFile;
import me.perch.elevator.utils.ActionbarUtil;
import me.perch.elevator.utils.MessageUtil;
import me.perch.elevator.utils.SEMaterial;
// --- NEW IMPORT ---
import me.perch.elevator.events.ElevatorAttemptEvent;
// ------------------
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.event.player.PlayerToggleSneakEvent;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;

public class Events implements Listener {
    private static final boolean NOT_LEGACY_1_8 = !Bukkit.getVersion().contains("1.8");
    public static final Map<Player, Cooldown> elevationCooldown = new HashMap<>();
    private final ElevatorPlugin elevatorPlugin;

    Events(ElevatorPlugin elevatorPlugin) {
        this.elevatorPlugin = elevatorPlugin;
    }

    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        PlayerData.getOptionalPlayerData(player)
                .flatMap(PlayerData::getElevatorBossBar)
                .ifPresent(ElevatorBossBar::hide);
        PlayerData.removePlayerData(player);
    }

    @EventHandler
    public void onPlayerMove(PlayerMoveEvent event) {
        if (!event.hasChangedPosition()) {
            return;
        }
        Location rawFrom = event.getFrom();
        Location rawTo = event.getTo();
        if (rawTo == null) {
            return;
        }

        Player player = event.getPlayer();

        if (player.getNoDamageTicks() > 0) {
            return;
        }

        if (player.getGameMode() == GameMode.SPECTATOR) {
            if (Variables.getInstance().isBossBarEnabled()) {
                PlayerData.getOptionalPlayerData(player).flatMap(PlayerData::getElevatorBossBar).ifPresent(ElevatorBossBar::hide);
            }
            return;
        }

        List<String> worldList = Variables.getInstance().getEnabledWorlds();
        if (!worldList.isEmpty() && !worldList.contains(player.getWorld().getName())) {
            return;
        }

        double fromY = round4(rawFrom.getY());
        double toY = round4(rawTo.getY());
        int fromBlockX = rawFrom.getBlockX();
        int fromBlockY = (int) Math.floor(fromY);
        int fromBlockZ = rawFrom.getBlockZ();
        int toBlockX = rawTo.getBlockX();
        int toBlockY = (int) Math.floor(toY);
        int toBlockZ = rawTo.getBlockZ();

        boolean movedBlock = fromBlockX != toBlockX
                || (fromBlockY != toBlockY && Math.abs(fromY - toY) < 1.0D)
                || fromBlockZ != toBlockZ;
        boolean updateBossBar = movedBlock && (Variables.getInstance().isBossBarEnabled() || Variables.getInstance().isAbEnabled());
        boolean movingUp = toY > fromY;

        if (!movingUp && !updateBossBar) {
            return;
        }

        double fromFracY = fromY - (double) fromBlockY;
        boolean specialBlock = (fromFracY == 0.8125D || fromFracY == 0.875D)
                && fromBlockX == toBlockX
                && fromBlockZ == toBlockZ;

        Location fromLoc = this.loc4Decimals(rawFrom, fromY);
        Location toLoc = this.loc4Decimals(rawTo, toY);

        PlayerData playerData = PlayerData.getPlayerData(player, true);

        if (updateBossBar && !specialBlock) {
            ResolvedElevator toMatch = this.resolveElevator(toLoc, true, false);
            if (toMatch != null && toMatch.combinationData != null) {
                ElevatorAttemptEvent attempt = new ElevatorAttemptEvent(player, toLoc);
                Bukkit.getPluginManager().callEvent(attempt);
                if (attempt.isCancelled() || !this.hasUsePermission(player, toMatch.combinationData)) {
                    playerData.getElevatorBossBar().ifPresent(ElevatorBossBar::hide);
                } else {
                    ElevatorCheck toCheck = new ElevatorCheck(player, toMatch.combinationData, toMatch.type);
                    toCheck.calculateFloors(toLoc);
                    int floors = toCheck.getNumberOfFloors();
                    if (floors > 1) {
                        int currentFloor = toCheck.getCurrentFloor(toLoc.getBlockY());
                        playerData.getElevatorBossBar().ifPresent((elevatorBossBar) -> {
                            elevatorBossBar.display(currentFloor, floors);
                        });
                        playerData.setCurrentFloor(currentFloor);
                        playerData.setTotalFloors(floors);
                        ActionbarUtil.sendActionbar(player, "&#48ab76Elevator &8• &fFloor &#7db597" + currentFloor + "&8/&#7db597" + floors);
                    } else {
                        playerData.getElevatorBossBar().ifPresent(ElevatorBossBar::hide);
                    }
                }
            } else {
                playerData.getElevatorBossBar().ifPresent(ElevatorBossBar::hide);
            }

            if (!movingUp) {
                return;
            }
        }

        if (!movingUp) {
            return;
        }

        if (isStepUp(fromBlockY, fromY, toY)) {
            return;
        }

        Location upOrigin = fromLoc;
        ResolvedElevator upMatch = this.resolveElevator(fromLoc, false, specialBlock);
        if ((upMatch == null || upMatch.combinationData == null || upMatch.type == null)
                && (fromLoc.getBlockX() != toLoc.getBlockX() || fromLoc.getBlockZ() != toLoc.getBlockZ())) {
            Location driftedOrigin = new Location(toLoc.getWorld(), toLoc.getBlockX(), fromLoc.getY(), toLoc.getBlockZ(), toLoc.getYaw(), toLoc.getPitch());
            ResolvedElevator driftedMatch = this.resolveElevator(driftedOrigin, false, false);
            if (driftedMatch != null && driftedMatch.combinationData != null && driftedMatch.type != null) {
                upMatch = driftedMatch;
                upOrigin = driftedOrigin;
            }
        }

        if (upMatch != null && upMatch.combinationData != null && upMatch.type != null) {
            ElevatorAttemptEvent attempt = new ElevatorAttemptEvent(player, upOrigin);
            Bukkit.getPluginManager().callEvent(attempt);
            if (attempt.isCancelled()) {
                return;
            }
            ElevatorCheck elevatorCheck = new ElevatorCheck(player, upMatch.combinationData, upMatch.type);
            this.handleElevation(player, playerData, upMatch.combinationData, elevatorCheck, upMatch.combinationData, upMatch.type, Direction.UP, upOrigin);
        }
    }

    @EventHandler
    public void onPlayerTeleport(PlayerTeleportEvent event) {
        Player player = event.getPlayer();
        PlayerData playerData = PlayerData.getPlayerData(player, false);
        if (playerData != null) {
            playerData.getElevatorBossBar().ifPresent(ElevatorBossBar::hide);
        }
    }

    @EventHandler
    public void onPlayerToggleSneakEvent(PlayerToggleSneakEvent event) {
        if (!event.isSneaking()) {
            return;
        }
        Player player = event.getPlayer();
        if (!player.getGameMode().equals(GameMode.SPECTATOR)) {
            String worldCurrent = player.getWorld().getName();
            List<String> worldList = Variables.getInstance().getEnabledWorlds();
            Location playerLoc = this.loc4Decimals(player.getLocation());
            if ((worldList.contains(worldCurrent) || worldList.isEmpty()) && playerLoc != null) {
                ResolvedElevator match = this.resolveElevator(playerLoc, false, false);

                if (match != null && match.combinationData != null) {
                    ElevatorAttemptEvent attempt = new ElevatorAttemptEvent(player, playerLoc);
                    Bukkit.getPluginManager().callEvent(attempt);
                    if (attempt.isCancelled()) {
                        return;
                    }
                }

                if (match != null && match.combinationData != null && match.type != null) {
                    this.handleElevation(player, PlayerData.getPlayerData(player, true), match.combinationData, new ElevatorCheck(player, match.combinationData, match.type), match.combinationData, match.type, Direction.DOWN, playerLoc);
                }
            }
        }
    }

    private boolean hasUsePermission(Player player, CombinationData combinationData) {
        return SEPerm.USE.hasPermission(player)
                || SEPerm.USE.hasPermission(player, String.valueOf(combinationData.getComboIndex()));
    }

    private ResolvedElevator resolveElevator(Location loc, boolean allowNonOccludingAnyY, boolean specialBlock) {
        Block targetBlock = loc.getBlock();
        ElevatorType type = null;
        CombinationData combinationData = null;

        if ((double)loc.getBlockY() == loc.getY() || (allowNonOccludingAnyY && !specialBlock)) {
            combinationData = CombinationCheck.isCombination(targetBlock.getRelative(BlockFace.DOWN), targetBlock.getRelative(BlockFace.DOWN, 2));
            if (combinationData == null) {
                combinationData = CombinationCheck.isCombination(targetBlock, targetBlock.getRelative(BlockFace.DOWN));
                if (combinationData != null) {
                    if (combinationData.getTopMaterial() == null || combinationData.getTopMaterial().isSpecialType(SEMaterial.SpecialType.PRESSURE_PLATE)) {
                        type = ElevatorType.PLATE;
                    }
                } else {
                    type = ElevatorType.BLOCK;
                }
            } else {
                type = ElevatorType.BLOCK;
            }
        }

        boolean isNonOccludingOffset = isNonOccludingOffset(loc.getY() - (double) loc.getBlockY());
        if ((isNonOccludingOffset || allowNonOccludingAnyY) && combinationData == null) {
            Block topBlock = targetBlock.getRelative(BlockFace.DOWN, specialBlock ? 1 : 0);
            Block botBlock = targetBlock.getRelative(BlockFace.DOWN, specialBlock ? 2 : 1);
            combinationData = CombinationCheck.isCombination(topBlock, botBlock);
            type = ElevatorType.NON_OCCLUDING;
        }

        if (NOT_LEGACY_1_8 && combinationData != null && combinationData.getTopMaterial() == SEMaterial.END_GATEWAY) {
            type = ElevatorType.NON_OCCLUDING;
        }

        return combinationData == null ? null : new ResolvedElevator(combinationData, type);
    }

    private record ResolvedElevator(CombinationData combinationData, ElevatorType type) {
    }

    private void handleElevation(final Player player, final PlayerData playerData, CombinationData combinationData, final ElevatorCheck finalElevatorCheck, final CombinationData finalComboData, final ElevatorType finalType, final Direction direction, final Location fromLoc) {
        if (finalElevatorCheck.hasElevator(direction)) {
            if (!this.hasUsePermission(player, combinationData)) {
                MessageUtil.send(player, MessagesFile.getInstance().getInvalidPermission());
            } else {
                if (elevationCooldown.containsKey(player)) {
                    MessageUtil.send(player, Variables.getInstance().getElevatorCooldownMessage().replaceAll("%cooldown%", String.valueOf(elevationCooldown.get(player).getTimeLeft())));
                } else if (!playerData.isDelayed() || player.isOp()) {
                    playerData.setDelayed(true);
                    (new BukkitRunnable() {
                        private final Location current = fromLoc.clone();
                        private long ticksWaited = 0L;
                        private int timeLeft = (int)(Variables.getInstance().getDelay() / 20L);

                        public void run() {
                            if (!player.isOnline() || !player.isValid() || !player.getWorld().equals(this.current.getWorld())) {
                                this.cancel();
                                playerData.setDelayed(false);
                                return;
                            }
                            Location pLoc = player.getLocation();
                            int py = pLoc.getBlockY();
                            int cy = this.current.getBlockY();
                            boolean isOnElevator = pLoc.getBlockX() == this.current.getBlockX()
                                    && (py == cy || py == cy - 1 || py == cy + 1)
                                    && pLoc.getBlockZ() == this.current.getBlockZ();
                            if (!isOnElevator && Variables.getInstance().getDelay() != 0L) {
                                this.cancel();
                                playerData.setDelayed(false);
                                ActionbarUtil.sendActionbar(player, Variables.getInstance().getElevatorCanceledMessage());
                            } else if (this.ticksWaited < Variables.getInstance().getDelay() && !player.isOp()) {
                                this.timeLeft = this.timeLeft <= 0 ? 0 : (int)(Variables.getInstance().getDelay() - this.ticksWaited) / 20;
                                ActionbarUtil.sendActionbar(player, Variables.getInstance().getElevatorDelayMessage().replaceAll("%seconds%", String.valueOf(this.timeLeft)));
                                ++this.ticksWaited;
                            } else {
                                this.cancel();
                                playerData.setDelayed(false);
                                (new Elevator(player, this.current, finalComboData, direction, finalType, finalElevatorCheck)).elevator();
                            }
                        }
                    }).runTaskTimer(this.elevatorPlugin, 0L, 1L);
                }
            }
        }
    }

    private static double round4(double y) {
        return Math.round(y * 10000.0) / 10000.0;
    }

    private static boolean isStepUp(int fromBlockY, double fromY, double toY) {
        double base = (double) fromBlockY;
        return toY == base + 0.0625D
                || toY == base + 0.1875D
                || toY == base + 0.375D
                || toY == base + 0.5D
                || toY == base + 0.75D
                || toY == base + 0.8125D
                || toY == base + 0.875D
                || toY == base + 0.4375D
                || toY == fromY + 0.5D
                || toY == fromY + 0.375D
                || toY == fromY + 0.1875D
                || toY == fromY + 0.125D;
    }

    private static boolean isNonOccludingOffset(double frac) {
        return frac == 0.0625D
                || frac == 0.1875D
                || frac == 0.375D
                || frac == 0.5D
                || frac == 0.8125D
                || frac == 0.875D
                || frac == 0.4375D;
    }

    private Location loc4Decimals(Location location) {
        if (location == null) return null;
        return loc4Decimals(location, round4(location.getY()));
    }

    private Location loc4Decimals(Location location, double roundedY) {
        Location clone = location.clone();
        clone.setY(roundedY);
        return clone;
    }
}