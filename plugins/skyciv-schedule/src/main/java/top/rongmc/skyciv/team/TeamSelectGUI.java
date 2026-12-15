package top.rongmc.skyciv.team;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.Team;
import org.jetbrains.annotations.NotNull;
import top.rongmc.skyciv.SkyCivPlugin;

import java.util.ArrayList;
import java.util.List;

/**
 * Large-chest (54) team picker: top row colored concrete, rows below = member heads.
 * Layout matches reference: col 0/2/4/6 = red / yellow / green / blue.
 */
public final class TeamSelectGUI implements InventoryHolder {
    public static final SkyTeam[] COLUMN_TEAMS = {SkyTeam.RED, SkyTeam.YELLOW, SkyTeam.GREEN, SkyTeam.BLUE};
    private static final int[] COLUMNS = {0, 2, 4, 6};
    private static final int MAX_HEADS = 5;

    private final SkyCivPlugin plugin;
    private final Inventory inventory;
    private final NamespacedKey teamKey;

    public TeamSelectGUI(SkyCivPlugin plugin) {
        this.plugin = plugin;
        this.teamKey = new NamespacedKey(plugin, "join_team");
        this.inventory = Bukkit.createInventory(this, 54, "§8选择队伍");
        refresh();
    }

    @Override
    public @NotNull Inventory getInventory() {
        return inventory;
    }

    public NamespacedKey teamKey() {
        return teamKey;
    }

    public void refresh() {
        inventory.clear();
        Scoreboard board = Bukkit.getScoreboardManager().getMainScoreboard();
        for (int i = 0; i < COLUMN_TEAMS.length; i++) {
            SkyTeam sky = COLUMN_TEAMS[i];
            int col = COLUMNS[i];
            inventory.setItem(col, concreteItem(sky));

            Team t = board.getTeam(sky.id());
            List<String> members = new ArrayList<>();
            if (t != null) {
                for (String entry : t.getEntries()) {
                    members.add(entryName(entry));
                }
            }
            for (int row = 0; row < MAX_HEADS; row++) {
                int slot = col + (row + 1) * 9;
                if (row < members.size()) {
                    inventory.setItem(slot, headItem(members.get(row)));
                }
            }
        }
    }

    private static String entryName(String entry) {
        try {
            var offline = Bukkit.getOfflinePlayer(java.util.UUID.fromString(entry));
            if (offline.getName() != null) {
                return offline.getName();
            }
        } catch (IllegalArgumentException ignored) {
            // legacy name entry
        }
        return entry;
    }

    private ItemStack concreteItem(SkyTeam sky) {
        Material mat = switch (sky) {
            case RED -> Material.RED_CONCRETE;
            case YELLOW -> Material.YELLOW_CONCRETE;
            case GREEN -> Material.LIME_CONCRETE;
            case BLUE -> Material.BLUE_CONCRETE;
        };
        ItemStack stack = new ItemStack(mat, 1);
        ItemMeta meta = stack.getItemMeta();
        meta.setDisplayName(sky.chatColor() + "加入" + sky.display());
        meta.setLore(List.of(
                "§7点击加入 " + sky.chatColor() + sky.display(),
                "§8加入后不可自行更换"
        ));
        meta.getPersistentDataContainer().set(teamKey, PersistentDataType.STRING, sky.id());
        stack.setItemMeta(meta);
        return stack;
    }

    private ItemStack headItem(String name) {
        ItemStack skull = new ItemStack(Material.PLAYER_HEAD, 1);
        SkullMeta meta = (SkullMeta) skull.getItemMeta();
        meta.setDisplayName("§f" + name);
        Player online = Bukkit.getPlayerExact(name);
        if (online != null) {
            meta.setOwningPlayer(online);
        } else {
            // Offline profile by name (Paper may resolve textures async)
            meta.setOwningPlayer(Bukkit.getOfflinePlayer(name));
        }
        skull.setItemMeta(meta);
        return skull;
    }

    public static void open(Player player, SkyCivPlugin plugin) {
        TeamSelectGUI gui = new TeamSelectGUI(plugin);
        player.openInventory(gui.getInventory());
    }

    public static boolean isSelectInventory(Inventory inv) {
        return inv != null && inv.getHolder() instanceof TeamSelectGUI;
    }

    public static void refreshAllOpen(SkyCivPlugin plugin) {
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (isSelectInventory(p.getOpenInventory().getTopInventory())) {
                Inventory top = p.getOpenInventory().getTopInventory();
                if (top.getHolder() instanceof TeamSelectGUI gui) {
                    gui.refresh();
                }
            }
        }
    }
}
