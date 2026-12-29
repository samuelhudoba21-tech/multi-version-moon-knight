package sk.moonknight;

import io.papermc.paper.event.player.PlayerShieldDisableEvent;
import java.util.*;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.inventory.meta.ArmorMeta;
import org.bukkit.inventory.meta.trim.ArmorTrim;
import org.bukkit.inventory.meta.trim.TrimMaterial;
import org.bukkit.inventory.meta.trim.TrimPattern;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.*;
import org.bukkit.event.inventory.*;
import org.bukkit.event.player.*;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.BundleMeta;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

public final class MoonKnightPlugin extends JavaPlugin implements Listener {
    private static final String NAME = "Aɴᴄɪᴇɴᴛ Sᴡᴏʀᴅ ᴏꜰ ᴛʜᴇ Mᴏᴏɴ Kɴɪɢʜᴛ";
    private enum Piece {
        SWORD(Material.NETHERITE_SWORD, NAME, 30, 256, 128),
        HELMET(Material.NETHERITE_HELMET, "Helmet of the Moon Knight", 0, 192, 128),
        CHEST(Material.NETHERITE_CHESTPLATE, "Chestplate of the Moon Knight", 0, 256, 256),
        LEGS(Material.NETHERITE_LEGGINGS, "Leggings of the Moon Knight", 0, 192, 256),
        BOOTS(Material.NETHERITE_BOOTS, "Boots of the Moon Knight", 0, 128, 128),
        PICK(Material.NETHERITE_PICKAXE, "Pickaxe of the Moon Knight", 0, 192, 192),
        AXE(Material.NETHERITE_AXE, "Axe of the Moon Knight", 0, 192, 192);
        final Material base; final String title; final Map<Material, Integer> cost = new HashMap<>();
        Piece(Material base, String title, int diamond, int quartz, int bone) {
            this.base = base; this.title = title;
            if (diamond > 0) cost.put(Material.DIAMOND_BLOCK, diamond);
            cost.put(Material.QUARTZ_BLOCK, quartz);
            cost.put(Material.BONE_BLOCK, bone);
            cost.put(base, 1);
        }
    }
    private final Map<UUID, UUID> hitBy = new HashMap<>();
    private final Map<UUID, Long> hitAt = new HashMap<>();
    private NamespacedKey idKey, killKey, pieceKey;

    @Override public void onEnable() {
        idKey = new NamespacedKey(this, "id");
        killKey = new NamespacedKey(this, "kills");
        pieceKey = new NamespacedKey(this, "piece");
        getServer().getPluginManager().registerEvents(this, this);
        getServer().getScheduler().runTaskTimer(this, this::tick, 20L, 20L);
    }

    // ---------- sword ----------
    private boolean isSword(ItemStack i) {
        return i != null && i.hasItemMeta()
                && i.getItemMeta().getPersistentDataContainer().has(idKey, PersistentDataType.STRING);
    }

    private int kills(ItemStack i) {
        return i.getItemMeta().getPersistentDataContainer().getOrDefault(killKey, PersistentDataType.INTEGER, 0);
    }

    private static Component line(String s, NamedTextColor c) {
        return Component.text(s, c).decoration(TextDecoration.ITALIC, false);
    }

    private void setKills(ItemStack item, int kills) {
        ItemMeta m = item.getItemMeta();
        m.getPersistentDataContainer().set(killKey, PersistentDataType.INTEGER, kills);
        int sharp = Math.min(10, 5 + kills);
        m.removeEnchant(Enchantment.SHARPNESS);
        m.addEnchant(Enchantment.SHARPNESS, sharp, true);
        m.lore(List.of(
                line("Forged beneath the light of the ancient moon...", NamedTextColor.GRAY),
                line("Once wielded by the Last Moon Knight.", NamedTextColor.GRAY),
                line("☾ The Moon remembers. ☽", NamedTextColor.DARK_PURPLE),
                line("Kills: " + kills, NamedTextColor.WHITE)));
        item.setItemMeta(m);
    }

    private Piece pieceOf(ItemStack i) {
        return Piece.valueOf(i.getItemMeta().getPersistentDataContainer().get(pieceKey, PersistentDataType.STRING));
    }

    private ItemStack create(Piece piece, int kills) {
        if (piece != Piece.SWORD) {
            ItemStack out = new ItemStack(piece.base);
            ItemMeta om = out.getItemMeta();
            om.displayName(line(piece.title, NamedTextColor.WHITE));
            om.setUnbreakable(true);
            tag(om, piece);
            if (om instanceof ArmorMeta am) {
                am.setTrim(new ArmorTrim(TrimMaterial.QUARTZ, piece == Piece.CHEST ? TrimPattern.SNOUT : TrimPattern.FLOW));
                ench(am, Enchantment.PROTECTION, 5);
            }
            switch (piece) {
                case HELMET -> { ench(om, Enchantment.RESPIRATION, 3); ench(om, Enchantment.AQUA_AFFINITY, 1); }
                case CHEST -> ench(om, Enchantment.THORNS, 3);
                case LEGS -> ench(om, Enchantment.SWIFT_SNEAK, 3);
                case BOOTS -> { ench(om, Enchantment.FEATHER_FALLING, 4); ench(om, Enchantment.DEPTH_STRIDER, 3);
                        ench(om, Enchantment.SOUL_SPEED, 3); }
                case PICK -> { om.setItemModel(NamespacedKey.minecraft("iron_pickaxe"));
                        ench(om, Enchantment.EFFICIENCY, 10); ench(om, Enchantment.FORTUNE, 5); }
                case AXE -> { om.setItemModel(NamespacedKey.minecraft("iron_axe"));
                        ench(om, Enchantment.EFFICIENCY, 10);
                        modifier(om, Attribute.ATTACK_DAMAGE, "axe_damage", 13);
                        modifier(om, Attribute.ATTACK_SPEED, "axe_speed", -3.0); }
                default -> { }
            }
            out.setItemMeta(om);
            return out;
        }
        ItemStack item = new ItemStack(Material.NETHERITE_SWORD);
        ItemMeta m = item.getItemMeta();
        m.displayName(line(NAME, NamedTextColor.WHITE));
        m.setItemModel(NamespacedKey.minecraft("iron_sword")); // white blade, no resource pack
        m.setUnbreakable(true);
        // Custom modifiers replace the defaults, so set both: 1 + 10 = 11 damage, 4 - 2.4 = 1.6 speed
        m.addAttributeModifier(Attribute.ATTACK_DAMAGE, new AttributeModifier(new NamespacedKey(this, "damage"),
                10, AttributeModifier.Operation.ADD_NUMBER, EquipmentSlotGroup.MAINHAND));
        m.addAttributeModifier(Attribute.ATTACK_SPEED, new AttributeModifier(new NamespacedKey(this, "speed"),
                -2.4, AttributeModifier.Operation.ADD_NUMBER, EquipmentSlotGroup.MAINHAND));
        m.addEnchant(Enchantment.FIRE_ASPECT, 2, true);
        m.addEnchant(Enchantment.LOOTING, 3, true);
        tag(m, piece);
        item.setItemMeta(m);
        setKills(item, kills);
        return item;
    }

    private void tag(ItemMeta m, Piece piece) {
        m.getPersistentDataContainer().set(pieceKey, PersistentDataType.STRING, piece.name());
        m.getPersistentDataContainer().set(idKey, PersistentDataType.STRING, getConfig().getString("id." + piece, ""));
    }

    private void ench(ItemMeta m, Enchantment e, int level) { m.addEnchant(e, level, true); }

    private void modifier(ItemMeta m, Attribute attribute, String key, double value) {
        m.addAttributeModifier(attribute, new AttributeModifier(new NamespacedKey(this, key), value,
                AttributeModifier.Operation.ADD_NUMBER, EquipmentSlotGroup.MAINHAND));
    }

    private void markCrafted(Player p, Piece piece) {
        getConfig().set("id." + piece, UUID.randomUUID().toString());
        getConfig().set("crafted." + piece, true);
        getConfig().set("by." + piece, p.getName());
        saveConfig();
        p.getInventory().addItem(create(piece, 0));
        Bukkit.broadcast(line("☾ " + p.getName() + " vyrobil " + piece.title + "!", NamedTextColor.LIGHT_PURPLE));
    }

    // ---------- /moon menu ----------
    private static final class Menu implements InventoryHolder {
        Inventory inv;
        @Override public Inventory getInventory() { return inv; }
    }

    @Override public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (sender instanceof Player p) openMenu(p);
        return true;
    }

    private void openMenu(Player p) {
        Menu menu = new Menu();
        menu.inv = Bukkit.createInventory(menu, 9, Component.text("Moon Knight recepty"));
        for (Piece piece : Piece.values()) {
            ItemStack icon = new ItemStack(piece.base);
            ItemMeta m = icon.getItemMeta();
            m.displayName(line(piece.title, NamedTextColor.WHITE));
            List<Component> lore = new ArrayList<>();
            piece.cost.forEach((type, n) -> lore.add(line(n + "x " + type.name().toLowerCase().replace('_', ' '), NamedTextColor.GRAY)));
            if (getConfig().getBoolean("crafted." + piece))
                lore.add(line("Už vyrobil: " + getConfig().getString("by." + piece, "?"), NamedTextColor.RED));
            else lore.add(line("Klikni a vyrob", NamedTextColor.GREEN));
            m.lore(lore);
            icon.setItemMeta(m);
            menu.inv.setItem(piece.ordinal(), icon);
        }
        p.openInventory(menu.inv);
    }

    @EventHandler public void onMenu(InventoryClickEvent e) {
        if (!(e.getView().getTopInventory().getHolder() instanceof Menu)) return;
        e.setCancelled(true);
        int slot = e.getRawSlot();
        if (slot < 0 || slot >= Piece.values().length) return;
        Player p = (Player) e.getWhoClicked();
        Piece piece = Piece.values()[slot];
        if (getConfig().getBoolean("crafted." + piece)) { p.sendMessage("Toto už niekto vyrobil."); return; }
        ItemStack[] items = p.getInventory().getStorageContents();
        for (var need : piece.cost.entrySet()) {
            int have = 0;
            for (ItemStack i : items) if (i != null && i.getType() == need.getKey() && !isSword(i)) have += i.getAmount();
            if (have < need.getValue()) { p.sendMessage("Nemáš všetky suroviny."); return; }
        }
        for (var need : piece.cost.entrySet()) {
            int left = need.getValue();
            for (ItemStack i : items) {
                if (left == 0 || i == null || i.getType() != need.getKey() || isSword(i)) continue;
                int take = Math.min(left, i.getAmount());
                i.setAmount(i.getAmount() - take);
                left -= take;
            }
        }
        p.getInventory().setStorageContents(items);
        markCrafted(p, piece);
        p.closeInventory();
    }

    @EventHandler public void onMenuDrag(InventoryDragEvent e) {
        if (e.getView().getTopInventory().getHolder() instanceof Menu) e.setCancelled(true);
    }

    // ---------- pickaxe and axe ----------
    private final Set<UUID> mining = new HashSet<>();

    private boolean flag(ItemStack i, String name) {
        return i.getItemMeta().getPersistentDataContainer().has(new NamespacedKey(this, name), PersistentDataType.BYTE);
    }

    @EventHandler public void onSwap(PlayerSwapHandItemsEvent e) {
        Player p = e.getPlayer();
        ItemStack pick = p.getInventory().getItemInMainHand();
        if (!wears(pick, Piece.PICK)) return;
        e.setCancelled(true);
        String name = p.isSneaking() ? "big" : "silk";
        boolean on = !flag(pick, name);
        ItemMeta m = pick.getItemMeta();
        NamespacedKey key = new NamespacedKey(this, name);
        if (on) m.getPersistentDataContainer().set(key, PersistentDataType.BYTE, (byte) 1);
        else m.getPersistentDataContainer().remove(key);
        if (name.equals("silk")) {
            m.removeEnchant(Enchantment.SILK_TOUCH);
            m.removeEnchant(Enchantment.FORTUNE);
            ench(m, on ? Enchantment.SILK_TOUCH : Enchantment.FORTUNE, on ? 1 : 5);
        }
        pick.setItemMeta(m);
        String text = name.equals("big") ? (on ? "3x3" : "1x1") : (on ? "Silk Touch" : "Fortune V");
        p.sendActionBar(line("☾ " + text, NamedTextColor.WHITE));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onMine(BlockBreakEvent e) {
        Player p = e.getPlayer();
        ItemStack pick = p.getInventory().getItemInMainHand();
        if (!wears(pick, Piece.PICK) || !flag(pick, "big") || mining.contains(p.getUniqueId())) return;
        BlockFace face = p.getTargetBlockFace(6);
        if (face == null) return;
        Block center = e.getBlock();
        mining.add(p.getUniqueId());
        for (int a = -1; a <= 1; a++) for (int b = -1; b <= 1; b++) {
            if (a == 0 && b == 0) continue;
            Block next = face.getModY() != 0 ? center.getRelative(a, 0, b)
                    : face.getModX() != 0 ? center.getRelative(0, a, b) : center.getRelative(a, b, 0);
            if (Tag.MINEABLE_PICKAXE.isTagged(next.getType()) && next.getType().getHardness() >= 0) p.breakBlock(next);
        }
        mining.remove(p.getUniqueId());
    }

    @EventHandler public void onShield(PlayerShieldDisableEvent e) {
        if (e.getDamager() instanceof Player a && wears(a.getInventory().getItemInMainHand(), Piece.AXE))
            e.setCooldown(e.getCooldown() * 2);
    }

    // ---------- crafting table ----------
    private Piece match(ItemStack[] grid) {
        if (grid.length != 9) return null;
        Map<Material, Integer> have = new HashMap<>();
        for (ItemStack i : grid) {
            if (i == null || i.getType().isAir()) continue;
            if (isSword(i)) return null;
            have.merge(i.getType(), i.getAmount(), Integer::sum);
        }
        for (Piece p : Piece.values())
            if (!getConfig().getBoolean("crafted." + p) && have.keySet().equals(p.cost.keySet())
                    && p.cost.entrySet().stream().allMatch(e -> have.get(e.getKey()) >= e.getValue())) return p;
        return null;
    }

    @EventHandler public void onPrepare(PrepareItemCraftEvent e) {
        Piece piece = match(e.getInventory().getMatrix());
        if (piece != null) e.getInventory().setResult(create(piece, 0));
    }

    @EventHandler(priority = EventPriority.LOW) public void onTake(InventoryClickEvent e) {
        if (!(e.getInventory() instanceof CraftingInventory inv) || e.getSlotType() != InventoryType.SlotType.RESULT
                || match(inv.getMatrix()) == null) return;
        Piece piece = match(inv.getMatrix());
        e.setCancelled(true);
        Player p = (Player) e.getWhoClicked();
        if (p.getInventory().firstEmpty() < 0) { p.sendMessage("Uvoľni si jeden slot v inventári."); return; }
        ItemStack[] grid = inv.getMatrix();
        Map<Material, Integer> left = new HashMap<>(piece.cost);
        for (int s = 0; s < grid.length; s++) {
            if (grid[s] == null || grid[s].getType().isAir()) continue;
            int take = Math.min(grid[s].getAmount(), left.get(grid[s].getType()));
            left.merge(grid[s].getType(), -take, Integer::sum);
            grid[s].setAmount(grid[s].getAmount() - take);
        }
        inv.setMatrix(grid);
        inv.setResult(null);
        markCrafted(p, piece);
    }

    // ---------- effects, delivery, old copies ----------
    private void tick() {
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (p.isDead()) continue;
            for (Piece piece : Piece.values()) {
                if (!p.getUniqueId().toString().equals(getConfig().getString("pending." + piece))) continue;
                getConfig().set("pending." + piece, null);
                saveConfig();
                give(p, create(piece, piece == Piece.SWORD ? getConfig().getInt("pending-kills") : 0));
            }
            boolean holds = false;
            for (ItemStack i : p.getInventory().getContents()) {
                if (!isSword(i)) continue;
                String id = i.getItemMeta().getPersistentDataContainer().get(idKey, PersistentDataType.STRING);
                if (id.equals(getConfig().getString("id." + pieceOf(i)))) holds = true;
                else i.setAmount(0);
            }
            if (holds || isSword(p.getItemOnCursor())) effect(p, PotionEffectType.GLOWING, 0);
            armor(p);
        }
    }

    private boolean wears(ItemStack i, Piece piece) { return isSword(i) && pieceOf(i) == piece; }

    private void effect(Player p, PotionEffectType type, int level) {
        PotionEffect old = p.getPotionEffect(type);
        if (old == null || old.getAmplifier() < level || old.getDuration() < 40)
            p.addPotionEffect(new PotionEffect(type, 100, level, false, false, true));
    }

    private void armor(Player p) {
        PlayerInventory inv = p.getInventory();
        boolean h = wears(inv.getHelmet(), Piece.HELMET), c = wears(inv.getChestplate(), Piece.CHEST),
                l = wears(inv.getLeggings(), Piece.LEGS), b = wears(inv.getBoots(), Piece.BOOTS);
        boolean full = h && c && l && b;
        int bonus = full ? 1 : 0;
        if (h) { effect(p, PotionEffectType.STRENGTH, bonus); effect(p, PotionEffectType.FIRE_RESISTANCE, bonus); }
        if (c) effect(p, PotionEffectType.RESISTANCE, bonus);
        if (l) effect(p, PotionEffectType.REGENERATION, 1 + bonus);
        if (b) { effect(p, PotionEffectType.SPEED, 1 + bonus); effect(p, PotionEffectType.DOLPHINS_GRACE, 0); }
        NamespacedKey key = new NamespacedKey(this, "set_health");
        var health = p.getAttribute(Attribute.MAX_HEALTH);
        boolean has = health.getModifier(key) != null;
        if (full && !has) health.addTransientModifier(new AttributeModifier(key, 20,
                AttributeModifier.Operation.ADD_NUMBER, EquipmentSlotGroup.ANY));
        if (!full && has) health.removeModifier(key);
    }

    private void give(Player p, ItemStack sword) {
        PlayerInventory inv = p.getInventory();
        int slot = inv.firstEmpty();
        if (slot < 0) { slot = 9; p.getWorld().dropItemNaturally(p.getLocation(), inv.getItem(slot)); }
        inv.setItem(slot, sword);
    }

    private void transfer(UUID to, ItemStack item) {
        Player p = Bukkit.getPlayer(to);
        if (p != null && !p.isDead()) { give(p, item); return; }
        Piece piece = pieceOf(item);
        getConfig().set("pending." + piece, to.toString());
        if (piece == Piece.SWORD) getConfig().set("pending-kills", kills(item));
        saveConfig();
    }

    private Map<Piece, ItemStack> takeAll(Player p) {
        Map<Piece, ItemStack> found = new EnumMap<>(Piece.class);
        for (ItemStack i : p.getInventory().getContents())
            if (isSword(i)) { found.put(pieceOf(i), i.clone()); i.setAmount(0); }
        ItemStack cursor = p.getItemOnCursor();
        if (isSword(cursor)) { found.put(pieceOf(cursor), cursor.clone()); p.setItemOnCursor(null); }
        return found;
    }

    // ---------- fighting ----------
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onHit(EntityDamageByEntityEvent e) {
        if (!(e.getEntity() instanceof Player victim)) return;
        Entity d = e.getDamager();
        if (d instanceof Projectile pr && pr.getShooter() instanceof Player shooter) d = shooter;
        if (d instanceof Player a && !a.equals(victim)) {
            hitBy.put(victim.getUniqueId(), a.getUniqueId());
            hitAt.put(victim.getUniqueId(), System.currentTimeMillis());
        }
    }

    @EventHandler public void onKill(EntityDeathEvent e) {
        Player killer = e.getEntity().getKiller();
        if (killer == null || killer.equals(e.getEntity())) return;
        ItemStack hand = killer.getInventory().getItemInMainHand();
        if (wears(hand, Piece.SWORD)) setKills(hand, kills(hand) + 1);
    }

    @EventHandler(priority = EventPriority.HIGHEST) public void onDeath(PlayerDeathEvent e) {
        Player victim = e.getEntity();
        Map<Piece, ItemStack> items = new EnumMap<>(Piece.class);
        for (ItemStack d : e.getDrops()) if (isSword(d)) items.put(pieceOf(d), d.clone());
        takeAll(victim).forEach(items::putIfAbsent);
        e.getDrops().removeIf(this::isSword);
        e.getItemsToKeep().removeIf(this::isSword);
        hitAt.remove(victim.getUniqueId());
        Player killer = victim.getKiller();
        if (killer != null && !killer.equals(victim)) {
            items.values().forEach(i -> transfer(killer.getUniqueId(), i));
            return;
        }
        for (Piece piece : items.keySet()) {
            getConfig().set("crafted." + piece, false);
            getConfig().set("id." + piece, null);
            Bukkit.broadcast(line("☾ " + piece.title + " sa stratil. Recept je znova odomknutý.", NamedTextColor.GRAY));
        }
        saveConfig();
    }

    // LOWEST: move the sword before another combat log plugin reacts to the quit
    @EventHandler(priority = EventPriority.LOWEST) public void onQuit(PlayerQuitEvent e) {
        UUID id = e.getPlayer().getUniqueId();
        Long at = hitAt.remove(id);
        if (at == null || Bukkit.isStopping() || System.currentTimeMillis() - at > 30_000) return;
        takeAll(e.getPlayer()).values().forEach(i -> transfer(hitBy.get(id), i));
    }

    // ---------- protection ----------
    @EventHandler public void onDrop(PlayerDropItemEvent e) {
        if (isSword(e.getItemDrop().getItemStack())) e.setCancelled(true);
    }

    @EventHandler public void onClick(InventoryClickEvent e) {
        Player p = (Player) e.getWhoClicked();
        ItemStack a = e.getCurrentItem(), b = e.getCursor(), c = null;
        if (e.getHotbarButton() >= 0) c = p.getInventory().getItem(e.getHotbarButton());
        if (e.getClick() == ClickType.SWAP_OFFHAND) c = p.getInventory().getItemInOffHand();
        if (!isSword(a) && !isSword(b) && !isSword(c)) return;
        boolean ownInventory = e.getView().getTopInventory().getType() == InventoryType.CRAFTING;
        boolean bundle = (a != null && a.getItemMeta() instanceof BundleMeta)
                || (b != null && b.getItemMeta() instanceof BundleMeta);
        if (!ownInventory || bundle || e.getRawSlot() < 5) e.setCancelled(true);
    }

    @EventHandler public void onDrag(InventoryDragEvent e) {
        if (isSword(e.getOldCursor())
                && e.getRawSlots().stream().anyMatch(s -> s < e.getView().getTopInventory().getSize()))
            e.setCancelled(true);
    }

    private boolean holding(Player p) {
        return isSword(p.getInventory().getItemInMainHand()) || isSword(p.getInventory().getItemInOffHand());
    }

    private void blockStorage(PlayerInteractEntityEvent e) {
        Entity t = e.getRightClicked();
        if ((t instanceof ItemFrame || t instanceof ArmorStand || t instanceof Allay) && holding(e.getPlayer()))
            e.setCancelled(true);
    }
    @EventHandler public void onEntity(PlayerInteractEntityEvent e) { blockStorage(e); }
    @EventHandler public void onEntityAt(PlayerInteractAtEntityEvent e) { blockStorage(e); }
    @EventHandler public void onStand(PlayerArmorStandManipulateEvent e) {
        if (isSword(e.getPlayerItem())) e.setCancelled(true);
    }

    @EventHandler public void onBlock(PlayerInteractEvent e) {
        if (e.getAction() != Action.RIGHT_CLICK_BLOCK || e.getClickedBlock() == null || !holding(e.getPlayer())) return;
        String type = e.getClickedBlock().getType().name();
        if (type.endsWith("_SHELF") || type.equals("DECORATED_POT")) e.setCancelled(true);
    }

    @EventHandler public void onItemDamage(EntityDamageEvent e) {
        if (e.getEntity() instanceof Item i && isSword(i.getItemStack())) e.setCancelled(true);
    }
}
