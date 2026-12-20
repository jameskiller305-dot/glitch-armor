package dev.glitch.armor;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayList;
import java.util.List;

public final class GlitchArmorPlugin extends JavaPlugin implements TabExecutor {
    private AbilityManager abilities;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        ArmorItems.init(this);
        abilities = new AbilityManager(this);
        GlitchTask task = new GlitchTask(this, abilities);
        getServer().getPluginManager().registerEvents(new ArmorListener(this, abilities, task), this);
        Bukkit.getScheduler().runTaskTimer(this, task, 20L, 2L);
        var cmd = getCommand("glitch");
        if (cmd != null) {
            cmd.setExecutor(this);
            cmd.setTabCompleter(this);
        }
        getLogger().info("Glitch Armor loaded. Wear the Error.");
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0) {
            sender.sendMessage(Component.text("/glitch give [player] [helmet|chestplate|leggings|boots|all] | cast <ability> | reload",
                    NamedTextColor.AQUA));
            return true;
        }
        switch (args[0].toLowerCase()) {
            case "give" -> {
                if (!sender.hasPermission("glitcharmor.give")) { deny(sender); return true; }
                Player target = null;
                if (args.length >= 2) target = Bukkit.getPlayerExact(args[1]);
                if (target == null && sender instanceof Player self) target = self;
                if (target == null) { sender.sendMessage(Component.text("Player not found.", NamedTextColor.RED)); return true; }
                String which = args.length >= 3 ? args[2] : "all";
                List<Piece> give = new ArrayList<>();
                if (which.equalsIgnoreCase("all")) give.addAll(List.of(Piece.values()));
                else {
                    Piece p = Piece.byId(which);
                    if (p == null) { sender.sendMessage(Component.text("Unknown piece.", NamedTextColor.RED)); return true; }
                    give.add(p);
                }
                final Player receiver = target;
                for (Piece p : give) {
                    for (ItemStack left : receiver.getInventory().addItem(ArmorItems.create(p)).values()) {
                        receiver.getWorld().dropItemNaturally(receiver.getLocation(), left);
                    }
                }
                sender.sendMessage(Component.text("Gave Glitch Armor to " + target.getName() + ".", NamedTextColor.GREEN));
            }
            case "cast" -> {
                if (!(sender instanceof Player p)) { sender.sendMessage("Players only."); return true; }
                if (args.length < 2) { sender.sendMessage(Component.text("Usage: /glitch cast <scan|shift|dash|coord|overload>", NamedTextColor.RED)); return true; }
                Ability a = Ability.byKey(args[1]);
                if (a == null) { sender.sendMessage(Component.text("Unknown ability.", NamedTextColor.RED)); return true; }
                abilities.cast(p, a);
            }
            case "reload" -> {
                if (!sender.hasPermission("glitcharmor.reload")) { deny(sender); return true; }
                reloadConfig();
                sender.sendMessage(Component.text("Glitch Armor config reloaded.", NamedTextColor.GREEN));
            }
            default -> sender.sendMessage(Component.text("Unknown subcommand.", NamedTextColor.RED));
        }
        return true;
    }

    private void deny(CommandSender s) {
        s.sendMessage(Component.text("You don't have permission.", NamedTextColor.RED));
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> out = new ArrayList<>();
        if (args.length == 1) out.addAll(List.of("give", "cast", "reload"));
        else if (args.length == 2 && args[0].equalsIgnoreCase("give")) Bukkit.getOnlinePlayers().forEach(p -> out.add(p.getName()));
        else if (args.length == 3 && args[0].equalsIgnoreCase("give")) out.addAll(List.of("all", "helmet", "chestplate", "leggings", "boots"));
        else if (args.length == 2 && args[0].equalsIgnoreCase("cast")) for (Ability a : Ability.values()) out.add(a.key);
        String last = args.length == 0 ? "" : args[args.length - 1].toLowerCase();
        out.removeIf(s -> !s.toLowerCase().startsWith(last));
        return out;
    }
}
