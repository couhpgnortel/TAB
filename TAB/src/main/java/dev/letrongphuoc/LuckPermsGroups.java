package dev.letrongphuoc;

import java.lang.reflect.Method;
import java.util.UUID;
import org.bukkit.entity.Player;
import org.bukkit.plugin.RegisteredServiceProvider;

final class LuckPermsGroups {
    private final Object userManager;
    private final Method getUser;
    private final Method getPrimaryGroup;

    private LuckPermsGroups(Object userManager, Method getUser, Method getPrimaryGroup) {
        this.userManager = userManager;
        this.getUser = getUser;
        this.getPrimaryGroup = getPrimaryGroup;
    }

    static LuckPermsGroups hook(tab plugin) {
        if (!plugin.getServer().getPluginManager().isPluginEnabled("LuckPerms")) {
            return null;
        }

        try {
            Class<?> apiClass = Class.forName("net.luckperms.api.LuckPerms");
            RegisteredServiceProvider<?> provider = plugin.getServer().getServicesManager().getRegistration(apiClass);
            if (provider == null) {
                return null;
            }

            Object api = provider.getProvider();
            Object userManager = apiClass.getMethod("getUserManager").invoke(api);
            Method getUser = Class.forName("net.luckperms.api.model.user.UserManager").getMethod("getUser", UUID.class);
            Method getPrimaryGroup = Class.forName("net.luckperms.api.model.user.User").getMethod("getPrimaryGroup");
            return new LuckPermsGroups(userManager, getUser, getPrimaryGroup);
        } catch (ReflectiveOperationException | LinkageError ignored) {
            return null;
        }
    }

    String primaryGroup(Player player) {
        return primaryGroup(player.getUniqueId());
    }

    String primaryGroup(UUID uuid) {
        try {
            Object user = getUser.invoke(userManager, uuid);
            return user == null ? null : (String) getPrimaryGroup.invoke(user);
        } catch (ReflectiveOperationException ignored) {
            return null;
        }
    }
}
