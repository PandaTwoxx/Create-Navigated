# Functionality
1. Ability to do path finding and route navigation for A) Cars with wheels and B) planes/missiles with thrusters
2. Ability to do automated routes, e.g. leave docking connector, drive to point A, dock, drive to point B, dock, drive to docking connector
3. Ability to define road blocks and barrier blocks for Cars with wheels such that it does not pass barriers and stays on road blocks
4. Ability to define how the onboard navigation controller does motion, e.g. go forward at speed X → power link A, turn left → power link B + link D
5. Ability to connect multiple navigation controllers using contraption links on the controllers to a route display and remotely view individual contraptions
6. Ability to use route plans on navigation controllers to make planned and automated routes as described above
7. Ability for the contraptions to, using attached sensors, e.g. Lidar Sensor, Radar Sensor, Distance Sensor, Block Sensor, Camera, to detect blocks in the world and remember their locations to plan routes to stay on dedicated roads, not to collide, and to track other sable entities
8. Ability to use remote contraption controllers in order to remotely set automated route plans and to remotely control the onboard navigation controllers, connecting them via a contraption link bound to the contraption's link's network
9. Ability to link onboard sensors to navigation controllers
10. Ability for route plans to be specified for land/sea or air/sub crafts, aka crafts that move on a plane or crafts that are able to change in altitude.
11. Ability for 3d route plans to create ballistic trajectories/crusing speed
12. Ability for 2d route plans to set speed and road blocks along with docking locations
13. Gimbal block for missiles that can link to a sable contraptions navigation controller to aim the missile to the target while docked
14. Nuclear core that is the same as tnt with diff textures but with a huge explosion
15. Make a menu for the onboard contraption controller such that one can set the things outlined in function 4. and to set routes
16. The nuclear core is incredibly unstable unless contained in another form
17. The nuclear core may explode when gone critical
18. Add a High Efficiency Nuclear Battery that holds a ton of fe and is able to be charged by inputting fe
19. Make the Contraption Links go on the Onboard Navigation Controller, Remote Contraption Controller, and the Route Display
20. Make a storage disk that can store the world map the contraption has learned through its sensors
21. Nuclear Motors use the nuclear core to optimally make rotation
22. Nuclear Batteries are highly space efficient batteries

# Blocks
1. Onboard Navigation Controller
2. Contraption Link
3. Remote Contraption Controller
4. Gimbal
5. Nuclear Core
6. Route Plan
7. Route Display
8. Lidar Sensor - able to see distance of blocks in a 10x10 area around it - use menu to select boundaries of sensing - unable to pass through floor
9. Camera Sensor - able to see blocks in a 10x10 area around it - use menu to select boundaries of sensing - unable to pass through floor
10. Radar Sensor - able to target a sable entity in a 100 block radius around it, binding to the closest one to a ray extending forward from the top of the block or other applicable method.
11. Distance Sensor - able to detect distance of block directly in front of it
12. Block sensor - able to detect the type of block directly in front of it
13. Forward indicator - used by the onboard navigation controller to determine the front of the contraption
14. Storage Disk
15. Nuclear Battery
16. Nuclear Motor


# Recipe Ideas
Sensors: more advanced sensors use brass, diamonds, and precision mecha
Camera, 


# Code Documentation

## com.panda.createnavigated
### Config
Contains configuration parameters that can be defined in the config/createnavigated.json file i think

### Create Navigated
Main entrypoint for the client and the server

Makes the Create Registry and creative menu tab for create navigated
Registers Menus, Items, Blocks, Block Entities, and Data Comps

### Create Navigated Client
Entrypoint for the client side
Registers the configuration screen in neoforge based on Config.java
