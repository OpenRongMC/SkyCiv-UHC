package top.rongmc.skyciv.tutorial;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BookMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scheduler.BukkitTask;
import top.rongmc.skyciv.SkyCivPlugin;
import top.rongmc.skyciv.team.TeamSelectGUI;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Mandatory onboarding via vanilla written-book UI before team select.
 * Last page has a clickable confirm line → {@code /skytutorial confirm}.
 */
public final class TutorialService {
    private final SkyCivPlugin plugin;
    private final NamespacedKey doneKey;
    private final Set<UUID> gateReaders = new HashSet<>();
    private BukkitTask remindTask;

    public TutorialService(SkyCivPlugin plugin) {
        this.plugin = plugin;
        this.doneKey = new NamespacedKey(plugin, "tutorial_done");
    }

    public NamespacedKey doneKey() {
        return doneKey;
    }

    public boolean hasCompleted(Player player) {
        if (player == null) {
            return false;
        }
        return player.getPersistentDataContainer().getOrDefault(doneKey, PersistentDataType.BYTE, (byte) 0) == (byte) 1;
    }

    public void markCompleted(Player player) {
        player.getPersistentDataContainer().set(doneKey, PersistentDataType.BYTE, (byte) 1);
        gateReaders.remove(player.getUniqueId());
    }

    public void clearCompleted(Player player) {
        player.getPersistentDataContainer().remove(doneKey);
    }

    public boolean isGateReading(Player player) {
        return player != null && gateReaders.contains(player.getUniqueId());
    }

    public void clearGateReading(Player player) {
        if (player != null) {
            gateReaders.remove(player.getUniqueId());
        }
    }

    /** Force open the onboarding book until they click confirm on the last page. */
    public void openGate(Player player) {
        if (player == null || !player.isOnline()) {
            return;
        }
        if (plugin.isStreamObserver(player) || hasCompleted(player)) {
            return;
        }
        gateReaders.add(player.getUniqueId());
        ensureRemindTask();
        player.closeInventory();
        ItemStack book = createGateBook();
        // Put a copy in hotbar so they can right-click to reopen
        player.getInventory().setItem(8, book.clone());
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (!player.isOnline() || hasCompleted(player)) {
                return;
            }
            player.openBook(book);
            player.sendActionBar(Component.text("请翻页阅读，最后一页点击绿色文字确认", NamedTextColor.YELLOW));
            player.sendMessage("§e请阅读说明书（原版书本）。翻到最后一页，§a点击绿色【我已读完，去选队】§e。");
            player.sendMessage("§7若关掉了书：按 §f9§7 号键拿说明书右键打开，或输入 §e/skytutorial");
        });
    }

    public void confirmAndSelectTeam(Player player) {
        if (player == null) {
            return;
        }
        if (plugin.isStreamObserver(player)) {
            player.sendMessage("§c直播旁观号无需选队");
            return;
        }
        if (plugin.teams().teamOf(player).isPresent()) {
            markCompleted(player);
            player.sendMessage("§a说明书已确认（你已有队伍）");
            return;
        }
        markCompleted(player);
        player.sendMessage("§a说明书已确认，请选择队伍。");
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (player.isOnline() && plugin.teams().teamOf(player).isEmpty()) {
                TeamSelectGUI.open(player, plugin);
            }
        });
    }

    public void giveBook(Player player) {
        player.getInventory().addItem(createBook());
        player.sendMessage("§a已获得教程书 §7（也可输入 §e/skytutorial§7）");
    }

    public void openBook(Player player) {
        player.openBook(createBook());
    }

    /** Gate book: last page has clickable confirm. */
    public ItemStack createGateBook() {
        ItemStack book = new ItemStack(Material.WRITTEN_BOOK);
        BookMeta meta = (BookMeta) book.getItemMeta();
        meta.title(Component.text("SkyCiv 说明书"));
        meta.author(Component.text("SkyCiv"));
        meta.addPages(
                pageTitle("SkyCiv 空岛文明", NamedTextColor.DARK_PURPLE)
                        .append(Component.text("\n\n四队对抗：红 / 黄 / 绿 / 蓝。\n", NamedTextColor.BLACK))
                        .append(Component.text("地图 512×512，中心十字墙隔开。\n\n", NamedTextColor.BLACK))
                        .append(Component.text("读完并在最后一页点击确认后才能选队。\n", NamedTextColor.DARK_GRAY))
                        .append(Component.text("加入后不可自行换队。", NamedTextColor.DARK_GRAY))
                        .build(),
                pageTitle("魔法块", NamedTextColor.DARK_AQUA)
                        .append(Component.text("\n\n挖岛心唯一魔法块获取物资，\n挖掉后原地刷新。\n\n", NamedTextColor.BLACK))
                        .append(Component.text("每挖 10～20 次刷 1 只生物。\n", NamedTextColor.BLACK))
                        .append(Component.text("D1：前 100 次仅友好生物。", NamedTextColor.DARK_GRAY))
                        .build(),
                pageTitle("地图与信标", NamedTextColor.DARK_GREEN)
                        .append(Component.text("\n\nD1～D3 十字屏障；D4 开 PvP。\n", NamedTextColor.BLACK))
                        .append(Component.text("信标开局生成（岛心朝中心 20 格）。\n", NamedTextColor.BLACK))
                        .append(Component.text("信标被毁后死亡 → 旁观淘汰。\n", NamedTextColor.BLACK))
                        .append(Component.text("重生在岛心附近安全格。", NamedTextColor.DARK_GRAY))
                        .build(),
                pageTitle("五日流程", NamedTextColor.GOLD)
                        .append(Component.text("\n\nD1 基础物资\n", NamedTextColor.BLACK))
                        .append(Component.text("D2 深层 / 下界 / 试炼密室\n", NamedTextColor.BLACK))
                        .append(Component.text("D3 抬高 + 要塞门\n", NamedTextColor.BLACK))
                        .append(Component.text("D4 信标战\n", NamedTextColor.BLACK))
                        .append(Component.text("D5 缩圈终局", NamedTextColor.BLACK))
                        .build(),
                pageTitle("确认", NamedTextColor.DARK_GREEN)
                        .append(Component.text("\n\n翻完了吗？点击下面文字：\n\n", NamedTextColor.BLACK))
                        .append(Component.text("【我已读完，去选队】", NamedTextColor.DARK_GREEN, TextDecoration.UNDERLINED, TextDecoration.BOLD)
                                .clickEvent(ClickEvent.runCommand("/skytutorial confirm"))
                                .hoverEvent(HoverEvent.showText(Component.text("点击确认并打开选队", NamedTextColor.GREEN))))
                        .append(Component.text("\n\n也可稍后输入 /skytutorial", NamedTextColor.GRAY))
                        .build()
        );
        book.setItemMeta(meta);
        return book;
    }

    /** Normal readable copy (same content, confirm still works / no-ops if done). */
    public ItemStack createBook() {
        return createGateBook();
    }

    private static TextComponent.Builder pageTitle(String title, NamedTextColor color) {
        return Component.text().append(Component.text(title, color, TextDecoration.BOLD));
    }

    private void ensureRemindTask() {
        if (remindTask != null) {
            return;
        }
        remindTask = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            if (gateReaders.isEmpty()) {
                return;
            }
            for (UUID id : Set.copyOf(gateReaders)) {
                Player player = Bukkit.getPlayer(id);
                if (player == null || !player.isOnline()) {
                    gateReaders.remove(id);
                    continue;
                }
                if (hasCompleted(player) || plugin.teams().teamOf(player).isPresent() || plugin.isStreamObserver(player)) {
                    gateReaders.remove(id);
                    continue;
                }
                player.sendActionBar(Component.text(
                        "翻到说明书最后一页 → 点击绿色【我已读完，去选队】  |  /skytutorial 可重开",
                        NamedTextColor.GOLD));
            }
        }, 80L, 80L);
    }
}
