package top.rongmc.skyciv;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.generator.ChunkGenerator;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import top.rongmc.skyciv.barrier.CrossBarrierService;
import top.rongmc.skyciv.command.SkyCivCommand;
import top.rongmc.skyciv.command.SkyTeamCommand;
import top.rongmc.skyciv.command.SkyTutorialCommand;
import top.rongmc.skyciv.hud.IslandHudService;
import top.rongmc.skyciv.hud.PhaseHudService;
import top.rongmc.skyciv.phase.PhaseManager;
import top.rongmc.skyciv.phase.PhaseScheduler;
import top.rongmc.skyciv.team.SkyTeam;
import top.rongmc.skyciv.team.TeamLobbyListener;
import top.rongmc.skyciv.team.TeamSelectGUI;
import top.rongmc.skyciv.team.TeamService;
import top.rongmc.skyciv.tutorial.TutorialGateListener;
import top.rongmc.skyciv.tutorial.TutorialService;
import top.rongmc.skyciv.world.VoidChunkGenerator;

public final class SkyCivPlugin extends JavaPlugin {
    private PhaseManager phaseManager;
    private PhaseScheduler phaseScheduler;
    private TeamService teamService;
    private CrossBarrierService barrierService;
    private TeamLobbyListener teamLobbyListener;
    private IslandHudService hudService;
    private PhaseHudService phaseHudService;
    private TutorialService tutorialService;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        saveResource("phases.yml", false);

        teamService = new TeamService(this);
        barrierService = new CrossBarrierService(this, teamService);
        tutorialService = new TutorialService(this);
        hudService = new IslandHudService(this, teamService);
        phaseHudService = new PhaseHudService(this);
        teamService.setWorldName(getConfig().getString("world", "world"));
        barrierService.setWorldName(getConfig().getString("world", "world"));

        phaseManager = new PhaseManager(this);
        phaseManager.load();

        var cmd = getCommand("skyciv");
        if (cmd != null) {
            var executor = new SkyCivCommand(this, phaseManager);
            cmd.setExecutor(executor);
            cmd.setTabCompleter(executor);
        }
        var teamCmd = getCommand("skyteam");
        if (teamCmd != null) {
            var executor = new SkyTeamCommand(this, teamService);
            teamCmd.setExecutor(executor);
            teamCmd.setTabCompleter(executor);
        }
        var tutCmd = getCommand("skytutorial");
        if (tutCmd != null) {
            var tut = new SkyTutorialCommand(tutorialService);
            tutCmd.setExecutor(tut);
            tutCmd.setTabCompleter(tut);
        }

        getServer().getScheduler().runTask(this, this::postWorldInit);

        getLogger().info("SkyCivSchedule enabled (void generator registered).");
    }

    private void postWorldInit() {
        teamService.loadHoldFromConfig();
        teamService.ensureTeams();
        getServer().getPluginManager().registerEvents(barrierService, this);
        getServer().getPluginManager().registerEvents(phaseHudService, this);
        getServer().getPluginManager().registerEvents(new TutorialGateListener(this, tutorialService), this);
        teamLobbyListener = new TeamLobbyListener(this, teamService);
        teamService.setJoinHooks(
                player -> {
                    teamLobbyListener.clearGlass(player);
                    tutorialService.giveBook(player);
                },
                p -> {
                    if (isStreamObserver(p)) {
                        return;
                    }
                    teamLobbyListener.ensureGlassUnder(p);
                    if (!tutorialService.hasCompleted(p)) {
                        tutorialService.openGate(p);
                    } else {
                        TeamSelectGUI.open(p, this);
                    }
                    hudService.clear(p);
                }
        );
        getServer().getPluginManager().registerEvents(teamLobbyListener, this);
        barrierService.startParticles();
        // Don't force barriers on here — restoreAfterBoot applies the saved phase's rules.
        phaseManager.currentPhase().ifPresentOrElse(
                p -> barrierService.setEnabled(p.barriers(), false),
                () -> barrierService.setEnabled(true, false)
        );
        hudService.start();
        phaseHudService.start();

        phaseScheduler = new PhaseScheduler(this, phaseManager);
        phaseScheduler.start();

        var world = getServer().getWorld(getConfig().getString("world", "world"));
        if (world != null) {
            world.getWorldBorder().setCenter(0.0, 0.0);
            // Temporary default; restoreAfterBoot overwrites from current phase
            world.getWorldBorder().setSize(512.0);
            world.getWorldBorder().setDamageBuffer(0.0);
            world.getWorldBorder().setWarningDistance(5);
            Location hold = teamService.holdingLocation(world);
            world.setSpawnLocation(hold.getBlockX(), hold.getBlockY(), hold.getBlockZ());
        }

        getServer().getScheduler().runTaskLater(this, this::spawnBeaconsEarly, 40L);
        getServer().getScheduler().runTaskLater(this, () -> {
            phaseManager.restoreAfterBoot();
            restoreSharedArenaIfNeeded();
        }, 80L);

        getLogger().info("Teams + HUD + phase boss bar ready. Island Y=64, map ±256.");
    }

    private void restoreSharedArenaIfNeeded() {
        var spawner = Bukkit.getPluginManager().getPlugin("SkyCivSpawner");
        if (spawner == null || !spawner.isEnabled()) {
            return;
        }
        try {
            Object svc = spawner.getClass().getMethod("spawner").invoke(spawner);
            boolean placed = Boolean.TRUE.equals(svc.getClass().getMethod("trialChamberPlaced").invoke(svc));
            if (placed) {
                enableSharedPvpArena();
            }
        } catch (ReflectiveOperationException ignored) {
        }
    }

    private void spawnBeaconsEarly() {
        var beacon = Bukkit.getPluginManager().getPlugin("SkyCivBeacon");
        if (beacon == null || !beacon.isEnabled()) {
            getLogger().warning("SkyCivBeacon not loaded — cannot spawn team beacons");
            return;
        }
        try {
            beacon.getClass().getMethod("spawnAllTeamBeacons").invoke(beacon);
        } catch (ReflectiveOperationException e) {
            getLogger().warning("Failed to spawn beacons: " + e.getMessage());
        }
    }

    @Override
    public void onDisable() {
        if (phaseHudService != null) {
            phaseHudService.stop();
        }
        if (hudService != null) {
            hudService.stop();
        }
        if (barrierService != null) {
            barrierService.stopParticles();
        }
        if (phaseScheduler != null) {
            phaseScheduler.stop();
        }
        if (phaseManager != null) {
            phaseManager.saveState();
        }
    }

    @Override
    public @Nullable ChunkGenerator getDefaultWorldGenerator(@NotNull String worldName, @Nullable String id) {
        return new VoidChunkGenerator();
    }

    public PhaseManager getPhaseManager() {
        return phaseManager;
    }

    public TeamService teams() {
        return teamService;
    }

    public CrossBarrierService barriers() {
        return barrierService;
    }

    public TutorialService tutorial() {
        return tutorialService;
    }

    public PhaseHudService phaseHud() {
        return phaseHudService;
    }

    /**
     * Stream overlay accounts (SkyCivStream) must not be forced into tutorial/team select.
     */
    public boolean isStreamObserver(org.bukkit.entity.Player player) {
        if (player == null) {
            return false;
        }
        if (player.hasPermission("skyciv.stream.bypass")) {
            return true;
        }
        var stream = Bukkit.getPluginManager().getPlugin("SkyCivStream");
        if (stream == null || !stream.isEnabled()) {
            return false;
        }
        try {
            Object r = stream.getClass().getMethod("isObserver", org.bukkit.entity.Player.class).invoke(stream, player);
            return Boolean.TRUE.equals(r);
        } catch (ReflectiveOperationException e) {
            return false;
        }
    }

    /** Called by SkyCivSpawner after collective digs unlock the trial chamber. */
    public void enableSharedPvpArena() {
        if (barrierService != null) {
            barrierService.setSharedPvpZone(true);
        }
    }

    /** Called by SkyCivSpawner after an island elevates — refresh safe vanilla respawn points. */
    public void refreshTeamRespawns(String teamId) {
        if (teamService == null || teamId == null) {
            return;
        }
        SkyTeam team = SkyTeam.byId(teamId);
        if (team != null) {
            teamService.refreshTeamRespawns(team);
        }
    }

    public void reloadAll() {
        reloadConfig();
        phaseManager.load();
        teamService.setWorldName(getConfig().getString("world", "world"));
        teamService.loadHoldFromConfig();
        barrierService.setWorldName(getConfig().getString("world", "world"));
        teamService.ensureTeams();
        phaseManager.currentPhase().ifPresent(phaseHudService::refreshBossBar);
        getLogger().info("Reloaded config + phases.yml");
    }
}
