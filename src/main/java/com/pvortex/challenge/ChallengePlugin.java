package com.pvortex.challenge;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public class ChallengePlugin extends JavaPlugin implements CommandExecutor {

    private BukkitTask colorTask;
    private BukkitTask chaosTask;
    private boolean running = false;
    private final Random random = new Random();

    private final List<WheelOption> wheelOptions = List.of(
            new WheelOption("أخضر", NamedTextColor.GREEN, Material.EMERALD_BLOCK, Material.LIME_CONCRETE, 0x4C, 0xAF, 0x50),
            new WheelOption("أحمر", NamedTextColor.RED, Material.REDSTONE_BLOCK, Material.RED_CONCRETE, 0xC6, 0x28, 0x28),
            new WheelOption("أزرق", NamedTextColor.BLUE, Material.LAPIS_BLOCK, Material.BLUE_CONCRETE, 0x29, 0x62, 0xFF),
            new WheelOption("أصفر", NamedTextColor.YELLOW, Material.GOLD_BLOCK, Material.YELLOW_CONCRETE, 0xFF, 0xD6, 0x00),
            new WheelOption("أبيض", NamedTextColor.WHITE, Material.IRON_BLOCK, Material.WHITE_CONCRETE, 0xF5, 0xF5, 0xF5),
            new WheelOption("أسود", NamedTextColor.DARK_GRAY, Material.COAL_BLOCK, Material.BLACK_CONCRETE, 0x1A, 0x1A, 0x1A),
            new WheelOption("برتقالي", NamedTextColor.GOLD, Material.COPPER_BLOCK, Material.ORANGE_CONCRETE, 0xF5, 0x7C, 0x00),
            new WheelOption("بنفسجي", NamedTextColor.LIGHT_PURPLE, Material.AMETHYST_BLOCK, Material.PURPLE_CONCRETE, 0x8E, 0x24, 0xAA),
            new WheelOption("بني", NamedTextColor.GOLD, Material.SPRUCE_PLANKS, Material.BROWN_CONCRETE, 0x79, 0x55, 0x48),
            new WheelOption("رمادي", NamedTextColor.GRAY, Material.STONE, Material.GRAY_CONCRETE, 0x9E, 0x9E, 0x9E)
    );

    @Override
    public void onEnable() {
        if (getCommand("chal") != null) {
            getCommand("chal").setExecutor(this);
        }
        getLogger().info("ChallengePlugin3 enabled!");
    }

    @Override
    public void onDisable() {
        stopChallenge();
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0) {
            sender.sendMessage(Component.text("استخدم: /chal start أو /chal stop", NamedTextColor.YELLOW));
            return true;
        }
        if (args[0].equalsIgnoreCase("start")) {
            if (running) {
                sender.sendMessage(Component.text("التحدي شغّال بالفعل!", NamedTextColor.RED));
                return true;
            }
            startChallenge();
            Bukkit.broadcast(Component.text("تم تشغيل ChallengePlugin3! عجلة ألوان كل 10 ثواني وفوضى عالم كل 15 ثانية!", NamedTextColor.GREEN));
            return true;
        }
        if (args[0].equalsIgnoreCase("stop")) {
            stopChallenge();
            Bukkit.broadcast(Component.text("تم إيقاف التحدي.", NamedTextColor.RED));
            return true;
        }
        return false;
    }

    private void startChallenge() {
        running = true;

        // تحدي الألوان + عجلة أمام اللاعب كل 10 ثواني (200 tick)
        colorTask = new BukkitRunnable() {
            @Override
            public void run() {
                if (!running) {
                    cancel();
                    return;
                }
                for (Player player : Bukkit.getOnlinePlayers()) {
                    spinWheelAndChallenge(player);
                }
            }
        }.runTaskTimer(this, 20L, 200L);

        // فوضى عشوائية في العالم كل 15 ثانية (300 tick)
        chaosTask = new BukkitRunnable() {
            @Override
            public void run() {
                if (!running) {
                    cancel();
                    return;
                }
                triggerWorldChaos();
            }
        }.runTaskTimer(this, 300L, 300L);
    }

    private void stopChallenge() {
        running = false;
        if (colorTask != null) {
            colorTask.cancel();
            colorTask = null;
        }
        if (chaosTask != null) {
            chaosTask.cancel();
            chaosTask = null;
        }
    }

    private void spinWheelAndChallenge(Player player) {
        WheelOption finalTarget = wheelOptions.get(random.nextInt(wheelOptions.size()));

        Location spawnLoc = getWheelLocationInFront(player);
        World world = player.getWorld();
        BlockDisplay display = (BlockDisplay) world.spawnEntity(spawnLoc, EntityType.BLOCK_DISPLAY);
        display.setBlock(Bukkit.createBlockData(finalTarget.displayBlock));
        display.setInterpolationDuration(2);
        display.setInterpolationDelay(0);
        display.setTransformation(new Transformation(
                new Vector3f(-0.5f, -0.5f, -0.5f),
                new AxisAngle4f(0f, 0f, 1f, 0f),
                new Vector3f(1.0f, 1.0f, 1.0f),
                new AxisAngle4f(0f, 0f, 1f, 0f)
        ));

        // دوران العجلة لمدة 3 ثواني (15 خطوة كل 3 ticks)
        new BukkitRunnable() {
            int step = 0;
            final int totalSteps = 15;
            WheelOption currentShown = finalTarget;

            @Override
            public void run() {
                if (!running || !player.isOnline() || !display.isValid()) {
                    if (display.isValid()) display.remove();
                    cancel();
                    return;
                }

                Location front = getWheelLocationInFront(player);
                display.teleport(front);

                if (step < totalSteps) {
                    currentShown = wheelOptions.get(random.nextInt(wheelOptions.size()));
                    display.setBlock(Bukkit.createBlockData(currentShown.displayBlock));
                    float angle = (step * 0.85f);
                    display.setTransformation(new Transformation(
                            new Vector3f(-0.5f, -0.5f, -0.5f),
                            new AxisAngle4f(angle, 0f, 1f, 0f),
                            new Vector3f(1.0f, 1.0f, 1.0f),
                            new AxisAngle4f(0f, 0f, 1f, 0f)
                    ));
                    player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.7f, 1.2f + (step * 0.04f));
                    player.showTitle(Title.title(
                            Component.text("🎡 " + currentShown.name, currentShown.textColor),
                            Component.text("جاري اختيار اللون...", NamedTextColor.GRAY),
                            Title.Times.times(Duration.ZERO, Duration.ofMillis(350), Duration.ofMillis(100))
                    ));
                    step++;
                } else {
                    // تثبيت اللون النهائي
                    display.setBlock(Bukkit.createBlockData(finalTarget.displayBlock));
                    display.setTransformation(new Transformation(
                            new Vector3f(-0.5f, -0.5f, -0.5f),
                            new AxisAngle4f(0f, 0f, 1f, 0f),
                            new Vector3f(1.25f, 1.25f, 1.25f),
                            new AxisAngle4f(0f, 0f, 1f, 0f)
                    ));
                    player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 1f, 1.8f);
                    player.showTitle(Title.title(
                            Component.text("اللون: " + finalTarget.name, finalTarget.textColor),
                            Component.text("قف على بلوكة من هذا اللون (بدون صوف)!", NamedTextColor.YELLOW),
                            Title.Times.times(Duration.ofMillis(100), Duration.ofMillis(1500), Duration.ofMillis(300))
                    ));

                    // إزالة المجسم بعد 3 ثواني من التثبيت
                    Bukkit.getScheduler().runTaskLater(ChallengePlugin.this, () -> {
                        if (display.isValid()) display.remove();
                    }, 60L);

                    startCountdownCheck(player, finalTarget);
                    cancel();
                }
            }
        }.runTaskTimer(this, 0L, 3L);
    }

    private Location getWheelLocationInFront(Player player) {
        Location eye = player.getEyeLocation();
        Vector dir = eye.getDirection().normalize().multiply(3.2);
        Location target = eye.add(dir);
        target.setYaw(player.getLocation().getYaw());
        target.setPitch(0f);
        return target;
    }

    private void startCountdownCheck(Player player, WheelOption target) {
        new BukkitRunnable() {
            int secondsLeft = 7; // ما تبقى من دورة الـ 10 ثواني بعد دوران العجلة

            @Override
            public void run() {
                if (!running || !player.isOnline()) {
                    cancel();
                    return;
                }
                if (secondsLeft <= 0) {
                    if (isStandingOnColor(player, target)) {
                        player.sendMessage(Component.text("كفو! نجيت هذه المرة!", NamedTextColor.GREEN));
                        player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1f, 1f);
                    } else {
                        player.sendMessage(Component.text("خسرت! تم مسح المنطقة 32x32 وبتـرجع بعد 5 ثواني!", NamedTextColor.DARK_RED));
                        player.playSound(player.getLocation(), Sound.ENTITY_GENERIC_EXPLODE, 1f, 0.8f);
                        deleteAndRestoreArea32x32(player.getLocation());
                    }
                    cancel();
                    return;
                }
                player.sendActionBar(Component.text("اللون: " + target.name + " | الوقت: " + secondsLeft + " ثانية", target.textColor));
                secondsLeft--;
            }
        }.runTaskTimer(this, 0L, 20L);
    }

    private boolean isStandingOnColor(Player player, WheelOption target) {
        Block blockBelow = player.getLocation().clone().subtract(0, 0.5, 0).getBlock();
        Material type = blockBelow.getType();
        if (type.isAir()) {
            return false;
        }
        // استبعاد الصوف وسجاد الصوف بالكامل
        if (type.name().contains("WOOL")) {
            return false;
        }

        Color mapColor = blockBelow.getBlockData().getMapColor();
        WheelOption closest = findClosestColor(mapColor.getRed(), mapColor.getGreen(), mapColor.getBlue());
        return closest.name.equals(target.name);
    }

    private WheelOption findClosestColor(int r, int g, int b) {
        WheelOption best = wheelOptions.get(0);
        double bestDist = Double.MAX_VALUE;
        for (WheelOption c : wheelOptions) {
            double dr = r - c.r;
            double dg = g - c.g;
            double db = b - c.b;
            double dist = dr * dr + dg * dg + db * db;
            if (dist < bestDist) {
                bestDist = dist;
                best = c;
            }
        }
        return best;
    }

    private void triggerWorldChaos() {
        List<Player> players = new ArrayList<>(Bukkit.getOnlinePlayers());
        if (players.isEmpty()) return;

        Player p = players.get(random.nextInt(players.size()));
        World world = p.getWorld();
        int event = random.nextInt(4);

        switch (event) {
            case 0 -> {
                long newTime = random.nextBoolean() ? 1000L : 14000L;
                world.setTime(newTime);
                Bukkit.broadcast(Component.text("⚡ فوضى العالم: تم تغيير وقت العالم فجأة!", NamedTextColor.AQUA));
            }
            case 1 -> {
                boolean storm = random.nextBoolean();
                world.setStorm(storm);
                Bukkit.broadcast(Component.text("🌧️ فوضى العالم: " + (storm ? "بدأ المطر!" : "صفا الجو!"), NamedTextColor.AQUA));
            }
            case 2 -> {
                for (Player online : players) {
                    Vector push = new Vector(
                            (random.nextDouble() - 0.5) * 1.4,
                            0.65,
                            (random.nextDouble() - 0.5) * 1.4
                    );
                    online.setVelocity(push);
                    online.spawnParticle(Particle.CLOUD, online.getLocation(), 20, 0.5, 0.3, 0.5, 0.05);
                }
                Bukkit.broadcast(Component.text("💨 فوضى العالم: موجة رياح دفعت اللاعبين!", NamedTextColor.AQUA));
            }
            default -> {
                Location strikeLoc = p.getLocation().clone().add(random.nextInt(9) - 4, 0, random.nextInt(9) - 4);
                world.strikeLightningEffect(strikeLoc);
                world.spawnParticle(Particle.END_ROD, strikeLoc, 25, 0.8, 1.0, 0.8, 0.05);
                Bukkit.broadcast(Component.text("⚡ فوضى العالم: صاعقة وهمية ضربت قرب " + p.getName() + "!", NamedTextColor.AQUA));
            }
        }
    }

    private void deleteAndRestoreArea32x32(Location loc) {
        World world = loc.getWorld();
        if (world == null) return;

        int centerX = loc.getBlockX();
        int centerZ = loc.getBlockZ();
        int minY = Math.max(world.getMinHeight(), loc.getBlockY() - 24);
        int maxY = Math.min(world.getMaxHeight() - 1, loc.getBlockY() + 24);

        List<SavedBlock> savedBlocks = new ArrayList<>();

        for (int x = centerX - 16; x < centerX + 16; x++) {
            for (int z = centerZ - 16; z < centerZ + 16; z++) {
                for (int y = minY; y <= maxY; y++) {
                    Block b = world.getBlockAt(x, y, z);
                    if (!b.getType().isAir()) {
                        savedBlocks.add(new SavedBlock(x, y, z, b.getBlockData().clone()));
                        b.setType(Material.AIR, false);
                    }
                }
            }
        }

        // استرجاع المنطقة بعد 5 ثواني (100 tick)
        new BukkitRunnable() {
            @Override
            public void run() {
                for (SavedBlock sb : savedBlocks) {
                    Block b = world.getBlockAt(sb.x, sb.y, sb.z);
                    b.setBlockData(sb.data, false);
                }
                Bukkit.broadcast(Component.text("تم استرجاع المنطقة 32x32 زي ما كانت!", NamedTextColor.GREEN));
            }
        }.runTaskLater(this, 100L);
    }

    private record WheelOption(
            String name,
            NamedTextColor textColor,
            Material displayBlock,
            Material fallbackBlock,
            int r,
            int g,
            int b
    ) {}

    private record SavedBlock(int x, int y, int z, BlockData data) {}
}
