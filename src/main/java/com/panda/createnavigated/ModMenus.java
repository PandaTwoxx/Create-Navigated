package com.panda.createnavigated;

import com.panda.createnavigated.menu.CameraSensorMenu;
import com.panda.createnavigated.menu.CameraSensorScreen;
import com.panda.createnavigated.menu.GimbalMenu;
import com.panda.createnavigated.menu.GimbalScreen;
import com.panda.createnavigated.menu.LidarSensorMenu;
import com.panda.createnavigated.menu.LidarSensorScreen;
import com.panda.createnavigated.menu.NavControllerMenu;
import com.panda.createnavigated.menu.NavControllerScreen;
import com.panda.createnavigated.menu.RadarSensorMenu;
import com.panda.createnavigated.menu.RadarSensorScreen;
import com.panda.createnavigated.menu.RemoteContraptionControllerMenu;
import com.panda.createnavigated.menu.RemoteContraptionControllerScreen;
import com.panda.createnavigated.menu.RouteDisplayMenu;
import com.panda.createnavigated.menu.RouteDisplayScreen;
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

    public static final MenuEntry<CameraSensorMenu> CAMERA_SENSOR = CreateNavigated.REGISTRATE
            .menu("camera_sensor", CameraSensorMenu::new, () -> CameraSensorScreen::new)
            .register();

    public static final MenuEntry<LidarSensorMenu> LIDAR_SENSOR = CreateNavigated.REGISTRATE
            .menu("lidar_sensor", LidarSensorMenu::new, () -> LidarSensorScreen::new)
            .register();

    public static final MenuEntry<RadarSensorMenu> RADAR_SENSOR = CreateNavigated.REGISTRATE
            .menu("radar_sensor", RadarSensorMenu::new, () -> RadarSensorScreen::new)
            .register();

    public static final MenuEntry<RouteDisplayMenu> ROUTE_DISPLAY = CreateNavigated.REGISTRATE
            .menu("route_display", RouteDisplayMenu::new, () -> RouteDisplayScreen::new)
            .register();

    public static final MenuEntry<RemoteContraptionControllerMenu> REMOTE_CONTROLLER = CreateNavigated.REGISTRATE
            .menu("remote_controller", RemoteContraptionControllerMenu::new, () -> RemoteContraptionControllerScreen::new)
            .register();

    public static final MenuEntry<GimbalMenu> GIMBAL = CreateNavigated.REGISTRATE
            .menu("gimbal", GimbalMenu::new, () -> GimbalScreen::new)
            .register();

    public static void register() {}
}
