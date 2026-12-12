package com.novaris.yetki;

import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerCommandSendEvent;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class Main extends JavaPlugin implements Listener {

    @Override
    public void onEnable() {
        saveDefaultConfig();
        getServer().getPluginManager().registerEvents(this, this);
        getLogger().info("NovarisYetki aktif edildi!");
    }

    private boolean sinirsizYetkiliMi(Player player) {
        if (getConfig().getBoolean("op-bypass", true) && player.isOp()) {
            return true;
        }
        if (player.hasPermission("novaris.komut.hepsi")) {
            return true;
        }
        for (String grup : getConfig().getStringList("sinirsiz-gruplar")) {
            if (player.hasPermission("novaris.komut." + grup.toLowerCase(Locale.ROOT))) {
                return true;
            }
        }
        return false;
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onCommandSend(PlayerCommandSendEvent event) {
        Player player = event.getPlayer();

        if (sinirsizYetkiliMi(player)) {
            return;
        }

        Set<String> izinliKomutlar = new HashSet<>();

        // Herkesin ve tum yetkilerin gorebilecegi temel komutlari ekle
        for (String cmd : getConfig().getStringList("default")) {
            izinliKomutlar.add(cmd.toLowerCase(Locale.ROOT));
        }

        // Oyuncunun sahip oldugu grup yetkilerine gore ekstra komutlari ekle
        ConfigurationSection gruplar = getConfig().getConfigurationSection("gruplar");
        if (gruplar != null) {
            for (String grupAdi : gruplar.getKeys(false)) {
                if (player.hasPermission("novaris.komut." + grupAdi.toLowerCase(Locale.ROOT))) {
                    for (String cmd : gruplar.getStringList(grupAdi)) {
                        izinliKomutlar.add(cmd.toLowerCase(Locale.ROOT));
                    }
                }
            }
        }

        // Sadece izinli listedeki komutlari Tab tamamlamada birak, geri kalan her seyi gizle
        event.getCommands().removeIf(komut -> !izinliKomutlar.contains(komut.toLowerCase(Locale.ROOT)));
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onCommandPreprocess(PlayerCommandPreprocessEvent event) {
        Player player = event.getPlayer();

        if (sinirsizYetkiliMi(player)) {
            return;
        }

        String mesaj = event.getMessage().substring(1).trim();
        if (mesaj.isEmpty()) return;

        String anaKomut = mesaj.split(" ")[0].toLowerCase(Locale.ROOT);
        List<String> engelli = getConfig().getStringList("engelli-komutlar");

        for (String yasak : engelli) {
            if (anaKomut.equalsIgnoreCase(yasak)) {
                event.setCancelled(true);
                String uyari = getConfig().getString("engelli-mesaj", "&cBu komutu kullanma yetkiniz bulunmuyor.");
                player.sendMessage(ChatColor.translateAlternateColorCodes('&', uyari));
                return;
            }
        }
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (command.getName().equalsIgnoreCase("novarisyetki")) {
            if (!sender.hasPermission("novaris.yetki.admin")) {
                sender.sendMessage(ChatColor.RED + "Yetkiniz yok.");
                return true;
            }
            reloadConfig();
            sender.sendMessage(ChatColor.GREEN + "NovarisYetki yapilandirmasi yenilendi!");
            return true;
        }
        return false;
    }
}
