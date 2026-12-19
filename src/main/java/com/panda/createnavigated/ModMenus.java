package com.panda.createnavigated;

import com.panda.createnavigated.menu.NavControllerMenu;
import com.panda.createnavigated.menu.NavControllerScreen;
import com.tterrag.registrate.util.entry.MenuEntry;

public class ModMenus {
    public static final MenuEntry<NavControllerMenu> NAV_CONTROLLER = CreateNavigated.REGISTRATE
            .menu("nav_controller", NavControllerMenu::new, () -> NavControllerScreen::new)
            .register();

    public static void register(){

    }
}
