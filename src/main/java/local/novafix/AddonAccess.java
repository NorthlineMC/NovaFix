package local.novafix;

import com.viaversion.viaversion.api.Via;
import java.util.*;
import net.kyori.adventure.text.Component;
import org.bukkit.*;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.block.*;
import org.bukkit.event.entity.*;
import org.bukkit.event.inventory.*;
import org.bukkit.event.player.*;
import org.bukkit.inventory.*;
import xyz.xenondevs.nova.api.Nova;
import xyz.xenondevs.nova.api.protection.ProtectionIntegration;
import xyz.xenondevs.nova.api.tileentity.TileEntity;
import xyz.xenondevs.nova.world.player.WrappedPlayerInteractEvent;

/** Per-player feature gate. World automation is always server-side. */
public final class AddonAccess implements Listener, ProtectionIntegration {
    private static final Set<String> ADDONS = Set.of("machines","jetpacks","logistics","simple_upgrades","dewgarden");
    private final Map<UUID,Long> notices = new HashMap<>();
    private final Nova nova = Nova.getNova();
    private final NovaFix plugin;

    public AddonAccess(NovaFix plugin) {
        this.plugin = plugin;
        Bukkit.getPluginManager().registerEvents(this,plugin);
        nova.registerProtectionIntegration(this);
        plugin.getLogger().info("ViaVersion addon access enabled: Minecraft 26.3 (777) only.");
    }

    public static boolean restrictedProtocol(int protocol) { return protocol != 777; }

    public static boolean restricted(OfflinePlayer player) {
        if (!(player instanceof Player p) || !p.isOnline()) return false;
        if (!Bukkit.getPluginManager().isPluginEnabled("ViaVersion")) return false;
        var version = Via.getAPI().getPlayerProtocolVersion(p.getUniqueId());
        return version == null || restrictedProtocol(version.getVersion());
    }

    public boolean addon(ItemStack item) {
        if (item == null || item.isEmpty()) return false;
        var custom = nova.getItemRegistry().getOrNull(item);
        return custom != null && ADDONS.contains(custom.getId().getNamespace());
    }

    private boolean block(Location pos) {
        if (pos == null || !nova.getBlockManager().hasBlock(pos)) return false;
        var state = nova.getBlockManager().getBlock(pos);
        return state == null || ADDONS.contains(state.getBlock().getId().getNamespace());
    }

    private void hint(Player p) {
        long now=System.currentTimeMillis();
        if (now-notices.getOrDefault(p.getUniqueId(),0L)<2500) return;
        notices.put(p.getUniqueId(),now);
        p.sendActionBar(Component.text("Nova 附属功能需要 Minecraft 26.3，其他玩法可正常使用。"));
    }

    @EventHandler public void quit(PlayerQuitEvent e) { notices.remove(e.getPlayer().getUniqueId()); }

    @EventHandler(priority=EventPriority.MONITOR)
    public void join(PlayerJoinEvent e) {
        Player p=e.getPlayer();
        if (!restricted(p)) return;
        plugin.getLogger().info("Addon access limited for "+p.getName()+" (protocol "+
            Via.getAPI().getPlayerProtocolVersion(p.getUniqueId())+")");
    }

    @EventHandler(priority=EventPriority.LOWEST)
    public void wrapped(WrappedPlayerInteractEvent e) {
        if (interact(e.getEvent())) e.setActionPerformed(true);
    }
    private boolean interact(PlayerInteractEvent e) {
        Player p=e.getPlayer();
        if (!restricted(p)) return false;
        if (!addon(e.getItem()) && (e.getClickedBlock()==null || !block(e.getClickedBlock().getLocation()))) return false;
        e.setCancelled(true);
        hint(p);
        return true;
    }
    @EventHandler(priority=EventPriority.LOWEST)
    public void use(PlayerInteractEvent e) { interact(e); }

    @EventHandler(priority=EventPriority.LOWEST)
    public void consume(PlayerItemConsumeEvent e) {
        if (restricted(e.getPlayer()) && addon(e.getItem())) { e.setCancelled(true);hint(e.getPlayer()); }
    }

    @EventHandler(priority=EventPriority.LOWEST)
    public void shoot(EntityShootBowEvent e) {
        if (e.getEntity() instanceof Player p && restricted(p) && (addon(e.getBow()) || addon(e.getConsumable()))) {
            e.setCancelled(true);hint(p);
        }
    }

    @EventHandler(priority=EventPriority.LOWEST)
    public void entity(PlayerInteractEntityEvent e) {
        Player p=e.getPlayer();
        if (restricted(p) && addon(p.getInventory().getItem(e.getHand()))) { e.setCancelled(true);hint(p); }
    }

    @EventHandler(priority=EventPriority.LOWEST)
    public void damage(EntityDamageByEntityEvent e) {
        if (e.getDamager() instanceof Player p && restricted(p) && addon(p.getInventory().getItemInMainHand())) {
            e.setCancelled(true);hint(p);
        }
    }

    @EventHandler(priority=EventPriority.LOWEST)
    public void place(BlockPlaceEvent e) {
        if (restricted(e.getPlayer()) && addon(e.getItemInHand())) { e.setCancelled(true);hint(e.getPlayer()); }
    }

    @EventHandler(priority=EventPriority.LOWEST)
    public void destroy(BlockBreakEvent e) {
        Player p=e.getPlayer();
        if (restricted(p) && (block(e.getBlock().getLocation())||addon(p.getInventory().getItemInMainHand()))) {
            e.setCancelled(true);hint(p);
        }
    }

    public static boolean addonCommand(String line) {
        String[] a=line.trim().toLowerCase(Locale.ROOT).split("\\s+");
        String root=a[0].substring(a[0].lastIndexOf(':')+1).replaceFirst("^/+","");
        if (root.equals("ni")||root.equals("novaitems")) return true;
        if (!root.equals("nova") || a.length<2) return false;
        return Set.of("items","give","giveclientsidestack","recipe","recipes","usage","usages").contains(a[1]);
    }

    @EventHandler(priority=EventPriority.LOWEST,ignoreCancelled=true)
    public void command(PlayerCommandPreprocessEvent e) {
        if (addonCommand(e.getMessage()) && restricted(e.getPlayer())) {
            e.setCancelled(true);hint(e.getPlayer());
        }
    }

    @EventHandler(priority=EventPriority.LOWEST)
    public void swap(PlayerSwapHandItemsEvent e) {
        if (e.getPlayer().isSneaking() && (e.getMainHandItem()==null || e.getMainHandItem().isEmpty()) && (e.getOffHandItem()==null || e.getOffHandItem().isEmpty())
                && restricted(e.getPlayer()) && e.getPlayer().hasPermission("nova.command.items")) {
            e.setCancelled(true);hint(e.getPlayer());
        }
    }

    @EventHandler(priority=EventPriority.LOWEST)
    public void open(InventoryOpenEvent e) {
        if (!(e.getPlayer() instanceof Player p) || !restricted(p)) return;
        if (novaMenu(e.getView().title())) { e.setCancelled(true);hint(p); }
    }
    private static boolean novaMenu(Component title) {
        var font=title.style().font();
        if (font!=null && font.namespace().equals("nova") && font.value().startsWith("gui_")) return true;
        return title.children().stream().anyMatch(AddonAccess::novaMenu);
    }

    @EventHandler(priority=EventPriority.LOWEST)
    public void click(InventoryClickEvent e) {
        if (!(e.getWhoClicked() instanceof Player p) || !restricted(p)) return;
        ItemStack carried=e.getCursor();
        ItemStack swap=e.getHotbarButton()>=0?p.getInventory().getItem(e.getHotbarButton()):
            e.getClick()==ClickType.SWAP_OFFHAND?p.getInventory().getItemInOffHand():null;
        boolean result=e.getSlotType()==InventoryType.SlotType.RESULT;
        boolean armor=e.getSlotType()==InventoryType.SlotType.ARMOR;
        boolean trail=e.getInventory().getHolder()!=null &&
            e.getInventory().getHolder().getClass().getName().equals("trail.TrailPacks$Bag");
        boolean insert=addon(carried)||addon(swap);
        boolean quick=e.isShiftClick() && addon(e.getCurrentItem()) && e.getClickedInventory()==p.getInventory();
        if ((result && addon(e.getCurrentItem())) || (armor && insert) ||
            (quick && e.getInventory().getType()==InventoryType.CRAFTING) ||
            (trail && ((e.getRawSlot()>=46 && e.getRawSlot()<=52 && insert) || (e.getRawSlot()==49 && e.isRightClick() && carried.isEmpty() && e.getCurrentItem()!=null && e.getCurrentItem().getType()==Material.SMITHING_TABLE))) ||
            (e.getSlotType()==InventoryType.SlotType.CRAFTING && insert)) {
            e.setCancelled(true);hint(p);
        }
    }

    @EventHandler(priority=EventPriority.LOWEST)
    public void craft(CraftItemEvent e) {
        if (!(e.getWhoClicked() instanceof Player p) || !restricted(p)) return;
        if (addon(e.getRecipe().getResult()) || Arrays.stream(e.getInventory().getMatrix()).anyMatch(this::addon)) {
            e.setCancelled(true);hint(p);
        }
    }

    @EventHandler(priority=EventPriority.LOWEST)
    public void drag(InventoryDragEvent e) {
        if (!(e.getWhoClicked() instanceof Player p) || !restricted(p) || !addon(e.getOldCursor())) return;
        if (e.getRawSlots().stream().anyMatch(i -> e.getView().getSlotType(i)==InventoryType.SlotType.ARMOR)) {
            e.setCancelled(true);hint(p);
        }
    }

    @EventHandler(ignoreCancelled=true)
    public void fly(PlayerToggleFlightEvent e) {
        Player p=e.getPlayer();
        if (e.isFlying() && (p.getGameMode()==GameMode.SURVIVAL||p.getGameMode()==GameMode.ADVENTURE)
                && restricted(p) && addon(p.getInventory().getChestplate())) {e.setCancelled(true);hint(p);}
    }

    // Protection checks also cover Nova interactions that bypass Bukkit's vanilla block events.
    @Override public boolean canBreak(OfflinePlayer p,ItemStack i,Location l){return !restricted(p)||(!addon(i)&&!block(l));}
    @Override public boolean canPlace(OfflinePlayer p,ItemStack i,Location l){return !restricted(p)||!addon(i);}
    @Override public boolean canUseBlock(OfflinePlayer p,ItemStack i,Location l){return canBreak(p,i,l);}
    @Override public boolean canUseItem(OfflinePlayer p,ItemStack i,Location l){return canPlace(p,i,l);}
    @Override public boolean canInteractWithEntity(OfflinePlayer p,Entity e,ItemStack i){return !restricted(p)||!addon(i);}
    @Override public boolean canHurtEntity(OfflinePlayer p,Entity e,ItemStack i){return !restricted(p)||!addon(i);}
    @Override public boolean canBreak(TileEntity t,ItemStack i,Location l){return true;}
    @Override public boolean canPlace(TileEntity t,ItemStack i,Location l){return true;}
    @Override public boolean canUseBlock(TileEntity t,ItemStack i,Location l){return true;}
    @Override public boolean canUseItem(TileEntity t,ItemStack i,Location l){return true;}
    @Override public boolean canInteractWithEntity(TileEntity t,Entity e,ItemStack i){return true;}
    @Override public boolean canHurtEntity(TileEntity t,Entity e,ItemStack i){return true;}
}
