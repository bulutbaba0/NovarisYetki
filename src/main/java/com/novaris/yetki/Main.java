package com.novaris.yetki;

import com.destroystokyo.paper.event.brigadier.AsyncPlayerSendCommandsEvent;
import com.mojang.brigadier.tree.CommandNode;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class Main extends JavaPlugin implements Listener {

    private static final Locale TR_LOCALE = Locale.forLanguageTag("tr");

    @Override
    public void onEnable() {
        saveDefaultConfig();
        getServer().getPluginManager().registerEvents(this, this);
        getLogger().info("NovarisYetki (Paper 1.21.8 Brigadier) aktif edildi!");
    }

    private String kucult(String metin) {
        return metin.toLowerCase(TR_LOCALE).trim();
    }

    private boolean sinirsizYetkiliMi(Player player) {
        if (getConfig().getBoolean("op-bypass", true) && player.isOp()) {
            return true;
        }
        if (player.hasPermission("novaris.komut.hepsi")) {
            return true;
        }
        for (String grup : getConfig().getStringList("sinirsiz-gruplar")) {
            if (player.hasPermission("novaris.komut." + kucult(grup))) {
                return true;
            }
        }
        return false;
    }

    private Set<String> oyuncununIzinliKomutlari(Player player) {
        Set<String> izinli = new HashSet<>();

        for (String cmd : getConfig().getStringList("ortak-komutlar")) {
            izinli.add(kucult(cmd));
        }

        ConfigurationSection gruplar = getConfig().getConfigurationSection("gruplar");
        if (gruplar != null) {
            for (String grupAdi : gruplar.getKeys(false)) {
                if (player.hasPermission("novaris.komut." + kucult(grupAdi))) {
                    for (String cmd : gruplar.getStringList(grupAdi)) {
                        izinli.add(kucult(cmd));
                    }
                }
            }
        }

        return izinli;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Bukkit.getScheduler().runTaskLater(this, () -> {
            if (event.getPlayer().isOnline()) {
                event.getPlayer().updateCommands();
            }
        }, 20L);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onBrigadierSend(AsyncPlayerSendCommandsEvent<?> event) {
        Player player = event.getPlayer();

        if (sinirsizYetkiliMi(player)) {
            return;
        }

        Set<String> izinliKomutlar = oyuncununIzinliKomutlari(player);

        // 1.21.8 Brigadier CommandNode agacindan sadece izinli olmayanlari cikar
        Iterator<? extends CommandNode<?>> it = event.getCommandNode().getChildren().iterator();
        while (it.hasNext()) {
            CommandNode<?> node = it.next();
            if (!izinliKomutlar.contains(kucult(node.getName()))) {
                it.remove();
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onCommandPreprocess(PlayerCommandPreprocessEvent event) {
        Player player = event.getPlayer();

        if (sinirsizYetkiliMi(player)) {
            return;
        }

        String mesaj = event.getMessage().substring(1).trim();
        if (mesaj.isEmpty()) return;

        String anaKomut = kucult(mesaj.split(" ")[0]);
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
        if (!command.getName().equalsIgnoreCase("novarisyetki")) {
            return false;
        }

        if (!sender.hasPermission("novaris.yetki.admin")) {
            sender.sendMessage(ChatColor.RED + "Yetkiniz yok.");
            return true;
        }

        if (args.length >= 2 && args[0].equalsIgnoreCase("kontrol")) {
            Player hedef = Bukkit.getPlayerExact(args[1]);
            if (hedef == null) {
                sender.sendMessage(ChatColor.RED + "Oyuncu bulunamadi: " + args[1]);
                return true;
            }
            List<String> aktifGruplar = new ArrayList<>();
            ConfigurationSection gruplar = getConfig().getConfigurationSection("gruplar");
            if (gruplar != null) {
                for (String grupAdi : gruplar.getKeys(false)) {
                    if (hedef.hasPermission("novaris.komut." + kucult(grupAdi))) {
                        aktifGruplar.add(grupAdi);
                    }
                }
            }
            sender.sendMessage(ChatColor.YELLOW + "Oyuncu: " + ChatColor.WHITE + hedef.getName()
                    + ChatColor.YELLOW + " | Sinirsiz: " + ChatColor.WHITE + sinirsizYetkiliMi(hedef));
            sender.sendMessage(ChatColor.YELLOW + "Aktif gruplar: " + ChatColor.GREEN + aktifGruplar);
            sender.sendMessage(ChatColor.YELLOW + "Izinli komut sayisi: " + ChatColor.AQUA + oyuncununIzinliKomutlari(hedef).size());
            return true;
        }

        reloadConfig();
        for (Player online : Bukkit.getOnlinePlayers()) {
            online.updateCommands();
        }
        sender.sendMessage(ChatColor.GREEN + "NovarisYetki yapilandirmasi ve komut agaci yenilendi!");
        return true;
    }
}
