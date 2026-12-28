package com.pvortex.challenge;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

public class ChallengePlugin extends JavaPlugin implements CommandExecutor {

    private BukkitTask colorTask;
    private BukkitTask chaosTask;
    private boolean running = false;
    private final Random random = new Random();

    // تُبنى تلقائياً من كل بلوكات ماينكرافت (باستثناء الصوف والسجاد والهواء)
    private List<WorldColorOption> allWorldColors = List.of();

    @Override
    public void onEnable() {
        if (getCommand("chal") != null) {
            getCommand("chal").setExecutor(this);
        }
        this.allWorldColors = buildAllWorldColors();
        getLogger().info("ChallengePlugin3 enabled! Loaded " + allWorldColors.size() + " world colors.");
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
            if (allWorldColors.isEmpty()) {
                allWorldColors = buildAllWorldColors();
            }
            startChallenge();
            Bukkit.broadcast(Component.text("تم تشغيل ChallengePlugin3! كل الألوان بالعالم (بدون صوف) كل دقيقة وفوضى كل 15 ثانية!", NamedTextColor.GREEN));
            return true;
        }
        if (args[0].equalsIgnoreCase("stop")) {
            stopChallenge();
            Bukkit.broadcast(Component.text("تم إيقاف التحدي.", NamedTextColor.RED));
            return true;
        }
        return false;
    }

    private List<WorldColorOption> buildAllWorldColors() {
        Map<Integer, WorldColorOption> uniqueByRgb = new LinkedHashMap<>();

        for (Material mat : Material.values()) {
            if (!mat.isBlock() || mat.isAir() || mat == Material.BARRIER || mat == Material.STRUCTURE_VOID) {
                continue;
            }
            String name = mat.name();
            if (name.contains("WOOL") || name.contains("CARPET")) {
                continue;
            }

            try {
                BlockData data = mat.createBlockData();
                Color mapColor = data.getMapColor();
                int r = mapColor.getRed();
                int g = mapColor.getGreen();
                int b = mapColor.getBlue();

                // تجاهل الألوان الفارغة أو غير المحددة
                if (r == 0 && g == 0 && b == 0 && !name.contains("BLACK") && !name.contains("OBSIDIAN") && !name.contains("COAL")) {
                    continue;
                }

                int rgbKey = (r << 16) | (g << 8) | b;
                if (!uniqueByRgb.containsKey(rgbKey)) {
                    String label = formatMaterialName(name);
                    uniqueByRgb.put(rgbKey, new WorldColorOption(label, mat, r, g, b));
                }
            } catch (Exception ignored) {
                // بعض البلوكات الخاصة لا تملك BlockData افتراضية
            }
        }

        return new ArrayList<>(uniqueByRgb.values());
    }

    private String formatMaterialName(String enumName) {
        String[] parts = enumName.toLowerCase().split("_");
        StringBuilder sb = new StringBuilder();
        for (String p : parts) {
            if (sb.length() > 0) sb.append(' ');
            sb.append(Character.toUpperCase(p.charAt(0))).append(p.substring(1));
        }
        return sb.toString();
    }

    private void startChallenge() {
        running = true;

        // تحدي الألوان + عجلة أمام اللاعب كل دقيقة (1200 tick)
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
        }.runTaskTimer(this, 20L, 1200L);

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
        if (allWorldColors.isEmpty()) return;

        WorldColorOption finalTarget = allWorldColors.get(random.nextInt(allWorldColors.size()));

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

        new BukkitRunnable() {
            int step = 0;
            final int totalSteps = 15;

            @Override
            public void run() {
                if (!running || !player.isOnline() || !display.isValid()) {
                    if (display.isValid()) display.remove();
                    cancel();
                    return;
                }

                display.teleport(getWheelLocationInFront(player));

                if (step < totalSteps) {
                    WorldColorOption shown = allWorldColors.get(random.nextInt(allWorldColors.size()));
                    display.setBlock(Bukkit.createBlockData(shown.displayBlock));
                    float angle = step * 0.85f;
                    display.setTransformation(new Transformation(
                            new Vector3f(-0.5f, -0.5f, -0.5f),
                            new AxisAngle4f(angle, 0f, 1f, 0f),
                            new Vector3f(1.0f, 1.0f, 1.0f),
                            new AxisAngle4f(0f, 0f, 1f, 0f)
                    ));
                    player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.7f, 1.2f + (step * 0.04f));
                    player.showTitle(Title.title(
                            Component.text("🎡 " + shown.name, TextColor.color(shown.r, shown.g, shown.b)),
                            Component.text("جاري اختيار لون من العالم...", NamedTextColor.GRAY),
                            Title.Times.times(Duration.ZERO, Duration.ofMillis(350), Duration.ofMillis(100))
                    ));
                    step++;
                } else {
                    display.setBlock(Bukkit.createBlockData(finalTarget.displayBlock));
                    display.setTransformation(new Transformation(
                            new Vector3f(-0.5f, -0.5f, -0.5f),
                            new AxisAngle4f(0f, 0f, 1f, 0f),
                            new Vector3f(1.25f, 1.25f, 1.25f),
                            new AxisAngle4f(0f, 0f, 1f, 0f)
                    ));
                    player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 1f, 1.8f);
                    TextColor targetColor = TextColor.color(finalTarget.r, finalTarget.g, finalTarget.b);
                    player.showTitle(Title.title(
                            Component.text("اللون: " + finalTarget.name, targetColor),
                            Component.text("قف على بلوكة بنفس اللون (بدون صوف)!", NamedTextColor.YELLOW),
                            Title.Times.times(Duration.ofMillis(100), Duration.ofMillis(1500), Duration.ofMillis(300))
                    ));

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

    private void startCountdownCheck(Player player, WorldColorOption target) {
        new BukkitRunnable() {
            int secondsLeft = 60;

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
                TextColor targetColor = TextColor.color(target.r, target.g, target.b);
                player.sendActionBar(Component.text("اللون: " + target.name + " | الوقت: " + secondsLeft + " ثانية", targetColor));
                secondsLeft--;
            }
        }.runTaskTimer(this, 0L, 20L);
    }

    private boolean isStandingOnColor(Player player, WorldColorOption target) {
        Block blockBelow = player.getLocation().clone().subtract(0, 0.5, 0).getBlock();
        Material type = blockBelow.getType();
        if (type.isAir()) {
            return false;
        }
        String typeName = type.name();
        if (typeName.contains("WOOL") || typeName.contains("CARPET")) {
            return false;
        }

        Color mapColor = blockBelow.getBlockData().getMapColor();
        double dr = mapColor.getRed() - target.r;
        double dg = mapColor.getGreen() - target.g;
        double db = mapColor.getBlue() - target.b;
        double distance = Math.sqrt(dr * dr + dg * dg + db * db);

        // سماحية مقبولة لتقارب درجات الألوان في العالم
        return distance <= 42.0;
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

    private record WorldColorOption(String name, Material displayBlock, int r, int g, int b) {}
    private record SavedBlock(int x, int y, int z, BlockData data) {}
}
