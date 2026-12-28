package me.perch.elevator.elevator;

import me.perch.elevator.Direction;
import me.perch.elevator.Variables;
import me.perch.elevator.utils.SEMaterial;
import java.util.Objects;
import java.util.TreeSet;
import org.bukkit.Location;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Player;

public class ElevatorCheck {
   private final Player player;
   private final CombinationData combinationData;
   private final ElevatorType type;
   private final TreeSet<Integer> totalFloors = new TreeSet<>();

   public ElevatorCheck(Player player, CombinationData combinationData, ElevatorType type) {
      this.player = player;
      this.combinationData = combinationData;
      this.type = type;
   }

   public void calculateFloors(Location location) {
      if (!location.getBlock().getType().name().endsWith("BED") && !location.getBlock().getType().name().startsWith("BED")) {
         for (int y = Variables.getInstance().getMinY(); y < Variables.getInstance().getMaxY(); ++y) {
            Location target_top = new Location(location.getWorld(), location.getBlockX(), y, location.getBlockZ());
            Location target_bottom = new Location(location.getWorld(), location.getBlockX(), y - 1, location.getBlockZ());
            Location blockFeet = new Location(location.getWorld(), target_top.getBlockX(), target_top.getBlockY() + 1, target_top.getBlockZ());
            Location blockBody = new Location(location.getWorld(), target_top.getBlockX(), target_top.getBlockY() + 2, target_top.getBlockZ());
            if ((this.combinationData.getTopMaterial() == null
                    || SEMaterial.match(target_top.getBlock().getRelative(BlockFace.DOWN), false) == this.combinationData.getTopMaterial())
                    && this.isElevator(target_top, target_bottom, blockFeet, blockBody)) {
               this.totalFloors.add(y);
            }
         }
      }
   }

   private boolean isElevator(Location targetTop, Location targetBottom, Location blockFeet, Location blockBody) {
      if (this.combinationData.getBotMaterial() == null
              || (SEMaterial.match(targetBottom.getBlock().getRelative(BlockFace.DOWN), false) == this.combinationData.getBotMaterial()
              && SEMaterial.match(targetBottom.getBlock().getRelative(BlockFace.DOWN), false).getData() == this.combinationData.getBotMaterial().getData())) {
         org.bukkit.block.Block topBlock = targetTop.getBlock().getRelative(BlockFace.DOWN);
         SEMaterial topMatch = SEMaterial.match(topBlock, false);
         if (this.combinationData.getTopMaterial() == null
                 && !Objects.equals(SEMaterial.SpecialType.of(topBlock), this.combinationData.getTopSpecialType())) {
            return false;
         } else if (this.combinationData.getTopMaterial() != null
                 && this.type != ElevatorType.PLATE
                 && SEMaterial.SpecialType.of(topBlock) != SEMaterial.SpecialType.TRAPDOOR
                 && (topMatch == null || topMatch.getData() != this.combinationData.getTopMaterial().getData())) {
            return false;
         } else if (this.type == ElevatorType.BLOCK) {
            return isPassableDestinationBlock(blockFeet) && isPassableDestinationBlock(blockBody);
         } else if (this.type == ElevatorType.PLATE) {
            if (!topBlock.isPassable() && SEMaterial.SpecialType.of(topBlock) != SEMaterial.SpecialType.PRESSURE_PLATE) {
               return false;
            }
            return isPassableDestinationBlock(blockFeet);
         } else {
            if (!isPassableDestinationBlock(blockFeet)) {
               return false;
            }
            return !requiresHeadCheck(topBlock) || isPassableDestinationBlock(blockBody);
         }
      } else {
         return false;
      }
   }

   static boolean requiresHeadCheck(org.bukkit.block.Block topBlock) {
      if (topBlock == null) {
         return true;
      }
      if (SEMaterial.SpecialType.of(topBlock) == SEMaterial.SpecialType.SLAB) {
         return true;
      }
      double surfaceHeight = topBlock.getBoundingBox().getMaxY() - topBlock.getY();
      return surfaceHeight > 0.2D;
   }

   private boolean isPassableDestinationBlock(Location loc) {
      return Variables.getInstance().getIgnoreList() == null
              || Variables.getInstance().getIgnoreList().contains(SEMaterial.match(loc.getBlock().getRelative(BlockFace.DOWN), true));
   }

   public boolean hasElevator(Direction direction) {
      return direction == Direction.UP ? this.hasElevatorUP() : this.hasElevatorDOWN();
   }

   private boolean isIntentionalJump() {
      return player.getVelocity().getY() > 0.25 && !player.isFlying();
   }

   private boolean hasElevatorUP() {
      if (!isIntentionalJump()) return false;
      final int columnX = this.combinationData.getOriginX();
      final int columnZ = this.combinationData.getOriginZ();
      final int startY = player.getLocation().getBlockY() + 2;
      for (int y = startY; y < Variables.getInstance().getMaxY(); ++y) {
         Location target_top = new Location(player.getWorld(), columnX, y, columnZ);
         Location target_bottom = new Location(player.getWorld(), columnX, y - 1, columnZ);
         Location blockFeet = new Location(player.getWorld(), target_top.getBlockX(), target_top.getBlockY() + 1, target_top.getBlockZ());
         Location blockBody = new Location(player.getWorld(), target_top.getBlockX(), target_top.getBlockY() + 2, target_top.getBlockZ());
         if ((this.combinationData.getTopMaterial() == null
                 || SEMaterial.match(target_top.getBlock().getRelative(BlockFace.DOWN), false) == this.combinationData.getTopMaterial())
                 && this.isElevator(target_top, target_bottom, blockFeet, blockBody)) {
            return true;
         }
      }
      return isIntentionalJump() && this.hasLazyFloor(Direction.UP, this.player.getLocation().getBlockY());
   }

   private boolean hasElevatorDOWN() {
      final int columnX = this.combinationData.getOriginX();
      final int columnZ = this.combinationData.getOriginZ();
      int currentPlayerY = (int)(Math.ceil(this.player.getLocation().getY()) - 1.0D);
      for (int y = currentPlayerY; y > Variables.getInstance().getMinY(); --y) {
         Location target_top = new Location(this.player.getWorld(), columnX, y, columnZ);
         Location target_bottom = new Location(this.player.getWorld(), columnX, y - 1, columnZ);
         Location blockFeet = new Location(this.player.getWorld(), target_top.getBlockX(), target_top.getBlockY() + 1, target_top.getBlockZ());
         Location blockBody = new Location(this.player.getWorld(), target_top.getBlockX(), target_top.getBlockY() + 2, target_top.getBlockZ());
         if ((this.combinationData.getTopMaterial() == null
                 || SEMaterial.match(target_top.getBlock().getRelative(BlockFace.DOWN), false) == this.combinationData.getTopMaterial())
                 && this.isElevator(target_top, target_bottom, blockFeet, blockBody)) {
            return true;
         }
      }
      return this.hasLazyFloor(Direction.DOWN, this.player.getLocation().getBlockY());
   }

   int getLazyFloor(Direction direction, int fromY) {
      if (direction == Direction.UP) {
         if (!Variables.getInstance().isLazyCheckTop()) return Integer.MIN_VALUE;
      } else if (!Variables.getInstance().isLazyCheckBottom()) {
         return Integer.MIN_VALUE;
      }
      int columnX = this.combinationData.getTopBlock() != null
              ? this.combinationData.getTopBlock().getX()
              : this.combinationData.getOriginX();
      int columnZ = this.combinationData.getTopBlock() != null
              ? this.combinationData.getTopBlock().getZ()
              : this.combinationData.getOriginZ();
      int step = direction == Direction.UP ? 1 : -1;
      int limitY = direction == Direction.UP ? Variables.getInstance().getMaxY() : Variables.getInstance().getMinY();
      for (int y = fromY + (direction == Direction.UP ? 2 : -3);
           step > 0 ? y < limitY : y > limitY;
           y += step) {
         Location location = new Location(this.player.getWorld(), columnX, y, columnZ);
         if (location.getBlock().getType().isSolid()
                 && location.getWorld().getBlockAt(location.clone().add(0.0D, 1.0D, 0.0D)).isEmpty()
                 && location.getWorld().getBlockAt(location.clone().add(0.0D, 2.0D, 0.0D)).isEmpty()
                 && (Variables.getInstance().getLazyCheckWhitelist().isEmpty()
                 || Variables.getInstance().isLazyCheckInvert() == !Variables.getInstance().getLazyCheckWhitelist().contains(SEMaterial.match(location.getBlock(), false)))) {
            return y;
         }
      }
      return Integer.MIN_VALUE;
   }

   private boolean hasLazyFloor(Direction direction, int fromY) {
      return this.getLazyFloor(direction, fromY) != Integer.MIN_VALUE;
   }

   public int getNumberOfFloors() {
      return this.totalFloors.size()
              + (!this.totalFloors.isEmpty()
              ? (this.hasLazyFloor(Direction.UP, this.totalFloors.last()) ? 1 : 0)
              + (this.hasLazyFloor(Direction.DOWN, this.totalFloors.first()) ? 1 : 0)
              : 0);
   }

   public int getCurrentFloor(int blockY) {
      if (this.totalFloors.isEmpty()) {
         return 0;
      }
      boolean hasLazyDown = this.hasLazyFloor(Direction.DOWN, this.totalFloors.first());
      boolean hasLazyUp = this.hasLazyFloor(Direction.UP, this.totalFloors.last());
      if (hasLazyDown && blockY + 1 < this.totalFloors.first()) {
         return 1;
      }
      if (hasLazyUp && blockY > this.totalFloors.last()) {
         return this.totalFloors.size() + (hasLazyDown ? 1 : 0) + 1;
      }
      Integer floor = this.totalFloors.floor(blockY + 1);
      return floor == null ? 0
              : this.totalFloors.headSet(floor, true).size()
              + (hasLazyDown ? 1 : 0);
   }
}
