package com.panda.createnavigated;

import com.panda.createnavigated.menu.CameraSensorMenu;
import com.panda.createnavigated.menu.CameraSensorScreen;
import com.panda.createnavigated.menu.ContraptionLinkMenu;
import com.panda.createnavigated.menu.ContraptionLinkScreen;
import com.panda.createnavigated.menu.NavControllerMenu;
import com.panda.createnavigated.menu.NavControllerScreen;
import com.panda.createnavigated.menu.RoutePlanMenu;
import com.panda.createnavigated.menu.RoutePlanScreen;
import com.tterrag.registrate.util.entry.MenuEntry;

public class ModMenus {
    public static final MenuEntry<NavControllerMenu> NAV_CONTROLLER = CreateNavigated.REGISTRATE
            .menu("nav_controller", NavControllerMenu::new, () -> NavControllerScreen::new)
            .register();

    public static final MenuEntry<RoutePlanMenu> ROUTE_PLAN = CreateNavigated.REGISTRATE
            .menu("route_plan", RoutePlanMenu::new, () -> RoutePlanScreen::new)
            .register();

    public static final MenuEntry<ContraptionLinkMenu> CONTRAPTION_LINK = CreateNavigated.REGISTRATE
            .menu("contraption_link", ContraptionLinkMenu::new, () -> ContraptionLinkScreen::new)
            .register();

    public static final MenuEntry<CameraSensorMenu> CAMERA_SENSOR = CreateNavigated.REGISTRATE
            .menu("camera_sensor", CameraSensorMenu::new, () -> CameraSensorScreen::new)
            .register();

    public static void register() {}
}
