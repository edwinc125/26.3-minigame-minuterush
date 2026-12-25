# Minute Rush

Minute Rush is a Fabric 26.3 minigame with three game modes, picked in the settings book:

- **Minute Rush** (the default): everyone receives the same randomly selected task, and the first player to complete it wins the round. The first player to reach 10 round wins takes the match. A round times out after 60 seconds and immediately starts a new task.
- **Gauntlet**: everyone gets the same list of 10 tasks and works through it in order, at their own pace. The first player to finish every task wins. See [Gauntlet](#gauntlet) below.
- **Time Attack**: everyone works through the same endless list for 15 minutes, scoring 1, 2 or 3 points per task by difficulty. Most points wins. See [Time Attack](#time-attack) below.

## Running

1. Install Java 25.
2. Run `./gradlew build`.
3. Use the generated Fabric server/client run configuration.

Anyone can use:

- `/minute-rush config` - open the settings book (the book in the first lobby hotbar slot does the same): difficulty, PvP, points to win, time per round, and bonuses (comeback help and double point rounds)
- `/minute-rush config mode <minute-rush|gauntlet>` - set the game mode
- `/minute-rush config tasks <5-15>` - set how many tasks a Gauntlet has
- `/minute-rush config time-limit <minutes>` - set the Gauntlet time limit (up to 120), or the Time Attack one (5 to 60) when the mode is Time Attack
- `/minute-rush config layout <in-order|any-order>` - Gauntlet tasks one at a time, or all at once in any order
- `/minute-rush tasks` - during a Gauntlet or Time Attack, open your task list as a book (ticks for done tasks, crosses for the rest)
- `/minute-rush config score <value>` - set the points needed to win
- `/minute-rush config duration <seconds>` - set the time per round
- `/minute-rush config difficulty <easy|medium|hard|progressive>` - set the match difficulty
- `/minute-rush config pvp <on|off>` - on: players can hurt each other all match; off: only during tasks that target another player
- `/minute-rush config comeback <on|off>` - turn comeback help on or off (see below)
- `/minute-rush config double-points <on|off>` - turn double point rounds on or off (see below)
- `/minute-rush stats` - your matches and wins, the players with the most wins, and the best Gauntlet times and Time Attack scores
- `/minute-rush spectate [player]` - for spectators during a match: choose a player to jump to, or jump straight to one
- `/minute-rush status` - inspect match state
- `/minute-rush reset` - vote to reset the match; all connected match participants must agree. Operators reset immediately
- `/voteskip [task]` - vote to skip the current round (in Gauntlet: vote to replace your current task for everyone, or task number `task` in any order)
- `/skiptask` - in Gauntlet, move your current task to the end of your list (after 2 minutes on it); in Time Attack, move on to the next task for no points (after 20 to 40 seconds on it, longer for skips in a row)

Settings changes are announced to everyone. Settings are locked for everyone, operators included, while a match is running; the book still opens to show them. Clicking a setting in the book plays a ding (a low note if the change was refused).
At match initialization, everyone is also told the selected difficulty, PvP setting, points target and round duration, and while the arena is prepared each setting is shown in the title in turn. In progressive mode, the title and chat show EASY MODE (green) when the arena is ready, then MEDIUM MODE (yellow) and HARD MODE (red) in the break before the first round of each new phase.

Operators can also use:

- `/minute-rush start` - start a match (requires at least two players)
- `/minute-rush solo-start` - start an isolated one-player testing match in a singleplayer world
- `/minute-rush solo-exit` - stop singleplayer testing and reset its score
- `/minute-rush skip` - skip the current round (useful while testing)
- `/minute-rush test <basic|movement|crafting|combat|interactive|death|quickfire|maths|survival|biomes>` - cycle through a task category
- `/minute-rush test skip` - skip the current category-test task

The task catalog covers placing, collecting, mining, jumping, traveling, sprinting, swimming, walking, repeated jumps, hold-item actions, player interaction, mob interaction, and interactable-block interaction. Reach-Y tasks require entering the exact target Y level (the floored player coordinate); players already at that level must leave and re-enter it. Completed task IDs are excluded for the match, and skipped or timed-out tasks wait for five other tasks before returning. If the possible task pool is exhausted, the game first relaxes the cooldown for uncompleted tasks; only when all possible tasks are completed can completed tasks repeat. Singleplayer deliberately excludes the player-player task because it has no second participant; the other task families use the same round lifecycle as multiplayer. Placement tasks no longer require coordinates: place the requested block anywhere, and the game detects the placement from your item-use stat. Tasks use per-player baselines so pre-existing inventory/stat progress does not falsely complete a round. Settings default to progressive difficulty, PvP on, comeback help on, double point rounds on, 10 points and 60 seconds, and can be changed from the settings book or the config commands. Changed settings are saved in `config/minuterush/settings.properties` and kept after a restart.

If all match participants disconnect, the match and world ticks pause until a participant rejoins. Scores, task progress and inventory are retained; spectators cannot keep a match running by themselves. This pause does not persist the match across a server shutdown or crash.

Task selection combines each catalog rarity with its action multiplier: crafting 1.50, movement/exploration 1.40, interactive/combat 1.25, mine/place/collect 0.80, and hold 0.40. Collection and mining tasks no longer grant starter items; players must obtain the required resources normally. The amount a collection task asks for is random by difficulty: Easy 4 to 32 (most often 7 or 8), Medium 2 to 16 (most often 4), Hard 2 to 8 (most often 2). The amount and the item then set the task's difficulty together: above an item's comfortable amount the task goes up a tier, and above three times that amount two tiers. Dirt, sand, gravel, cobblestone, planks and other bulk items never go up. Logs go up above 16, coal and most flowers above 8, raw iron above 6, most mob drops above 4, apples above 3, and saplings and flint above 2. So 2 apples are Medium and 7 are Hard. Progress is what you have now compared with the start of the round, so throwing items and picking them up again gains nothing, and items you use or drop stop counting.

Quickfire and maths answers are sent as ordinary chat messages. Generated letter and alphanumeric targets ignore letter case; maths division accepts equivalent decimal forms, not fractions. Deaths while trying to do a task keep the player's items and XP (lenient keep-inventory): during a death, kill, take-damage or player task round, and for the configured grace period afterward, a death by the task's own cause or a similar one is protected. Similar causes: fire and lava; drowning and suffocating; any kind of fall; being killed by any mob for "be killed by" and kill tasks; any projectile for projectile damage; another player for player tasks. Any other death drops the items as usual, so a death task can't be used as a free reset. This is decided for each player as they die; the match world's keepInventory game rule is never changed. After respawning, a player who had items is told whether they were kept or where they dropped ("Your items were dropped at X, Y, Z.").

Wood crafting includes both any-type and specific-type tasks. The 16-colour families have the same: craft wool, wool stairs, wool slabs, carpets, cushions, concrete powder, concrete stairs and slabs, dyed terracotta and stained glass, smelt glazed terracotta, place any of them, and mine concrete (made by wetting powder), each in one colour or "of any colour". Beds work the same way, and straw beds (three hay bales) need a village. A colour whose dye has a specific source (green, lime and cyan need cactus, brown needs a jungle, black and gray need squid) is only drawn when that biome is inside the border. Other crafts include ladders, boats, glass and panes, bricks, flower pots, terracotta, mushroom stew, paintings, item frames, fishing rods, bows, armor stands, shields, lanterns, chains, bread, scaffolding, compasses, clocks, TNT, bookshelves, spyglasses and cakes; 26.3's red shrub and leaf litter can be collected and placed. Poplar and shelf mushroom tasks require a Dappled Forest in the arena; pale oak requires a Pale Garden. The Nether is not reachable during a match (see below), so specific crimson and warped tasks remain available in category tests but are excluded from normal selection. The warden and breeze tasks require a predicted ancient city or trial chambers inside the border, respectively. As with village prediction, the seed-based survey does not guarantee that the structure actually generated; the warden check is conservative and does not detect every deep-dark area.

Every match is played in its own temporary world, created with the [Fantasy](https://github.com/NucleoidMC/fantasy) library (LGPL-3.0, bundled in the mod jar) under a new random seed. The lobby stays in the server's overworld and is never changed by a match: the world border, game rules, time of day and difficulty of the match belong to the match world. While it is prepared, the boss bar shows each step: generating the seed, selecting a location (5 candidates are surveyed), location found (its score out of 100 is posted in chat; operators also get the biome, structure and land breakdown and the coordinates), then generating terrain. In the lobby, the sidebar's title is the game mode, followed by that mode's settings (as on the first page of the settings book), then the players and spectators. Players wait in the lobby, free to move, and are only frozen once they are in the arena for the 5-second countdown. Anyone who joins mid-match is moved into the arena as a spectator. When the match ends, everyone returns to the lobby and the match world and its files are deleted. If the server stops mid-match the match world is gone on restart, and match players are sent back to the lobby when they next join.

Before the match world is created, the game surveys five candidate locations in the new seed, 3,000 to 30,000 blocks from its origin (strongholds don't generate near the origin), without generating any chunks, and selects the highest-scoring one. Locations with more than half their sampled surface underwater, or whose centre is mostly water, are rejected; the rest are scored equally on biome diversity, predicted structures, and the proportion of land. If four or more of the five candidates score below 53/100, the pool is re-evaluated once with a new seed. Preparation fails rather than selecting fewer than five candidates if it cannot find enough suitable locations. The world border grows to at most 1,500 by 1,500 blocks.

Survival tasks cover breeding (any animals, chickens, cows, sheep, pigs), eating (any food, apples, bread, carrots, potatoes, berries, melon, kelp, any raw or cooked meat) and cooking in a furnace or smoker, sleeping in a bed or straw bed (only at night) and setting a spawn point with a bed (only by day), placing any sapling, any flower or a specific one, mob drops (raw meats, fish, rotten flesh, arrows, spider eyes, gunpowder, ender pearls, slimeballs), earning XP, stripping logs, making paths, putting on armour or a carved pumpkin, opening workstations, dyeing a sheep, composting, trading, taming and getting poisoned or the Hunger effect. Eating is read from the trigger behind vanilla's "consume item" advancements, so planting a carrot doesn't count as eating it; breeding and taming are read from their advancement triggers too. Cooking counts when cooked food is taken out of a furnace, smoker or blast furnace (campfire cooking isn't credited to a player).

Biome tasks ask players to enter a biome (or any forest, ocean, taiga, jungle, savanna, badlands, mountain, river or beach). One is only offered when nobody is in that biome, it is inside the border, and every player is within 3.5 blocks per second of round time of a patch (210 blocks for a 60-second round); it is Simple when the furthest player is within 100 blocks, Easy within 200 and Medium beyond. Quickfire also has trivia (about 70 hand-written questions plus stack-size and recipe questions generated each round), unscrambling a word, typing one backwards, typing your biome or Y level, facing a direction for 5 seconds, spinning 2 or 3 times clockwise or anticlockwise, looking up while crouching, standing on a grass block, leaves or a log, entering a different biome, and getting within 3 blocks of another player (both score). Chat answers ignore case, spacing and a trailing "s", and accept numbers as digits or words. Trivia questions asked recently are saved in `config/minuterush/trivia-history.txt` so the next match avoids them. Standing tasks (on a block, or in complete darkness) and wearing tasks need you to get into that state after the task starts, and standing tasks aren't offered while someone already stands on that block.

Some tasks depend on the moment. Tasks that need hostile mobs (hitting, killing or being killed by zombies, skeletons, creepers, spiders and endermen, and their drops) only come up at night or in a thunderstorm, and are always at least Medium. Reach Y 140 needs 90-second rounds or longer, Reach Y 0 needs 75 seconds, Reach Y 20 and 120 need 60, and Reach Y 100 and drowning need 45. Throwing an egg only comes up 10 minutes into a match. Harvesting a crop needs a village; standing in powder snow, honey and pufferfish need their biomes.

Nether and End portals are disabled inside the match world, because they would lead to the server's real Nether and End and from there back to the lobby.

Each task also has a difficulty based on what it needs: **Simple** (no items, e.g. walking or hitting a mob; aqua bossbar text), **Easy** (green), **Medium** (yellow) and **Hard** (red). Tasks that need an item (craft, smelt, collect, mine, place, hold) are scored by how hard that item is to get from scratch in one round (`Obtainability`):

| Factor | Points |
| --- | --- |
| Raw material on the surface everywhere (logs, dirt, sand, gravel, flowers, cobblestone) | 0 |
| Near the surface or in a specific biome (coal, copper, clay, flint, sugar cane, cactus, stripped logs) | 1 |
| Mob drop (wool, leather, string, bone, feather, ink sac) or underground (iron, tuff, deepslate) | 2 |
| Deep ore (gold, redstone, lapis) or village only (hay bales, bread) | 3 |
| Rare (diamond, emerald) | 5 |
| Needs an iron pickaxe (gold, redstone) | +1 |
| Smelting / three or more smelts / seven or more | +1 (at least 2) / +2 / +3 (at least 5) |
| A lot of a scarce input (3 wool, armour's ingots, 8 terracotta) / six or more iron ingots | +1 / +2 |
| An extra processing step (water on concrete powder, a second smelt) | +1 |
| A second scarce ingredient | the harder of the two, +1 |
| Dye: white, light gray, red, yellow, blue / orange, pink, light blue, magenta, purple, black / gray, brown, green, lime / cyan (white wool needs none) | 2 / 3 / 4 / 5 |

0 to 1 points is Easy, 2 to 4 Medium, 5 or more Hard. For example: oak logs, stripped logs, coal, a stone pickaxe or a campfire are Easy; wool, leather, cobbled deepslate, copper and iron tools, copper and iron helmets and boots, stone, glass, stone bricks, a white or red bed, red concrete powder and straw beds are Medium; diamonds, emeralds, golden tools and armour, iron, copper and leather chestplates and leggings, stained glass, dyed terracotta, a blast furnace, a compass, a green or cyan bed and green concrete are Hard. Tasks that need no item are listed by id.

The match difficulty (`/minute-rush config difficulty <mode>`, default `progressive`) sets how often each tier comes up:

| Mode | Simple + Easy | Medium | Hard |
| --- | --- | --- | --- |
| `easy` | 60% | 30% | 10% |
| `medium` | 40% | 40% | 20% |
| `hard` | 30% | 45% | 25% |

`progressive` plays as `easy` for 5 minutes or 3N completed tasks, then `medium` for 7 minutes or 4N completed tasks (whichever comes first each time), then `hard` for the rest of the match. In every mode tasks are Simple or Easy only for 5 minutes or until 3N have been completed (whichever comes first), so players can gather resources first. A task counts as completed when someone finishes its round; rounds that time out or are skipped don't count. N is the number of players in the match: spectators are not counted, but players who disconnect and can still rejoin are. If a tier has no task possible in the arena, the other tiers share its chance.

The match difficulty also sets the Minecraft difficulty: `easy` plays on Easy, `medium` on Normal and `hard` on Hard, and `progressive` moves from Easy to Normal to Hard with its phases. Whatever the mode, the game stays on Easy while tasks are limited to Simple and Easy (the first 5 minutes or 3N completed tasks), including the arena wait and countdown. The difficulty only changes when a new task starts. The lobby is always on Peaceful: the server switches to it when it starts and again when each match ends. Players in survival are put in adventure mode in the lobby, so lobby items and the lobby can't be built with (creative and spectator players, and anyone running a category test, are left alone).

## Gauntlet

Set the mode with the heading of the settings book or `/minute-rush config mode gauntlet`. The settings book then shows the Gauntlet settings: difficulty, PvP, the number of tasks (default 10, 5 to 15), the time limit (default 30 minutes) and the layout (in order, the default, or any order). Points to win, time per round, comeback help and double point rounds only apply to Minute Rush.

- **The list.** When the countdown ends, the game picks one list for everyone. The first 2 tasks are Simple or Easy; the rest follow the match difficulty's mix (Easy, Medium or Hard; progressive plays as Medium). No task appears twice. Tasks that need another player are left out. Tasks that need a certain moment (hostile mobs at night, sleeping, setting a spawn point, eggs) only appear in the second half of the list, and only when Easy or Medium. Night and day tasks also have to fit the time of day players should reach them at: about 2 minutes a task, or at any point in the match when tasks can be done in any order. Biome tasks are judged by how far players can travel in the time per task (the time limit divided by the number of tasks, at least a minute). What players stand on at the start doesn't matter.
- **Playing.** Each player gets their current task as a title and in chat. When they finish it, everyone sees "Alex has finished task 3/10!" and the next task is shown. Mobs stay on Easy until the first player finishes 2 tasks, then use the match difficulty. The border grows as in Minute Rush, to at most 1,500 by 1,500.
- **Screen.** Each player has their own bossbar (their task, coloured by difficulty, and the time left) and their own sidebar: `Task 4/10:`, the task (wrapped over up to 3 lines), a blank line, then `Standings:` sorted live, e.g. `1. Alex 4/10`. Spectators see the standings. The action bar shows the leader, your tasks done and your place.
- **Any order.** With the any-order layout, every task is shown at once and can be done in any order; a task counts as soon as you complete it, and one action can complete several. Your sidebar is a checklist: a header with your count and the leader's (`6/10 done  Alex 8/10`), then each task with a green ✔ (done) or red ✘. Long descriptions are shortened for the sidebar ("Be killed by an enderman" fits as it is; "Face north and hold it for 5 seconds" becomes "Face north for 5 seconds"); trivia questions show as "Trivia question 1" and so on. If 15 tasks don't fit, done tasks fold into one line. Right clicking the **Task List** in your last hotbar slot, `/minute-rush tasks` or [Task list] in chat opens the full list as a book, with a [replace] button on each task you haven't done. The Task List can't be dropped, stored usefully or crafted with: a dropped copy disappears and you get it back. There is no `/skiptask` in any order: just pick another task. Deaths keep your items when they fit any task you haven't done yet.
- **Stuck?** After 2 minutes on a task, `/skiptask` (or the [Skip task] button in chat) moves it to the end of your list; you still have to do it. `/voteskip` votes to replace your current task with a new one for everyone who hasn't done it (players who have keep the credit); it passes with the same majority as a Minute Rush skip vote, among online players who haven't done it. If someone who hadn't voted does the task or leaves, the votes are counted again, so a vote can pass that way too. An operator's `/minute-rush skip` replaces their own current task straight away.
- **Chat answers.** Players reach quickfire, trivia and maths questions at different times, so a chat message that answers any chat task in the list is kept out of chat. It still counts for the sender, who sees it marked as hidden.
- **Deaths.** Lenient keep-inventory, as in Minute Rush: a death while trying to do your current task (by its cause or a similar one) keeps your items and XP. Other deaths drop them as usual.
- **Winning.** The first player to finish every task wins (players finishing on the same tick share the win). If the time limit runs out first, whoever has done the most tasks wins, ties going to whoever got there first. Warnings come at 10, 5 and 1 minutes and 30 seconds left. The final standings, with each player's time, stay up for 15 seconds before everyone returns to the lobby.

Disconnected players keep their progress and pick up where they left off when they rejoin. `/minute-rush solo-start` in Gauntlet mode gives a timed solo run.

## Time Attack

Set the mode with `/minute-rush config mode time-attack` or the settings book. Its settings are difficulty, PvP, the time limit (default 15 minutes, 5 to 60), comeback help and Bonus Awards.

- **The list.** Everyone gets the same list, worked through in order at their own pace, like an in-order Gauntlet. It starts with 20 tasks and grows by 10 whenever anyone gets within 5 of its end, so nobody runs out. The first 3 tasks are Simple or Easy. After that the match difficulty's mix applies; progressive goes by position in the list (Easy mix up to task 8, Medium up to task 15, then Hard), so tasks get harder the further you get. Mobs stay on Easy until the first player finishes 3 tasks, and in progressive step up to Normal and Hard as the furthest player reaches those parts of the list. Player tasks are left out, and night or mob tasks only appear from task 7, and only when Easy or Medium. Tasks that need night or day only come where players should reach them at the right time, at about 45 seconds a task.
- **Scoring.** Simple and Easy tasks are worth 1 point, Medium 2 and Hard 3. Everyone sees "Alex has finished task 7! +2 (12 points)". There are no double points.
- **Hard streak.** Each Hard task you finish after another Hard one scores a bonus: +1 for the 2nd, +2 for the 3rd and later ("+3 +2 Hard streak x3"). Easy and Medium tasks in between don't break it; skipping a Hard task ends it. The sidebar shows `Hard streak: N` while you have one.
- **Stuck?** `/skiptask` (or [Skip task] in chat, or [skip] in the book) moves you on to the next task, for no points; the skipped task doesn't come back. You can skip a Simple or Easy task after 20 seconds on it, Medium after 30 and Hard after 40. Skips in a row wait longer: the 2nd and 3rd add 20 seconds, and from the 4th it's 40 seconds more and costs 1 point (your score never goes below 0). Each task you finish takes one skip off the count. There's no vote to replace in Time Attack.
- **Screen.** Your sidebar shows your points, the time left, your task with what it's worth (`Task 7 (+2):`), then the live standings (`1. Alex 12 pts`). The bossbar shows your task and the clock, and `/minute-rush tasks` lists the tasks you've reached, with what each scored.
- **Comeback help.** With comeback help on, players 5 or more points behind the leader get Speed and Haste until they're back within 4.
- **Deaths.** Lenient keep-inventory, as in the other modes.
- **Bonus Awards** (on by default; `/minute-rush config bonus-awards on|off` or the book). When time runs out everyone is frozen and 3 secret awards are revealed, Mario Party style: "The first award is...", the award ("Explorer! Travelled the most blocks"), "And it goes to..." with a drumroll, then the winner ("Alex! with 4,812 blocks"). Each award is worth 1 point per 5 minutes of the match (2 to 6, so 3 in a 15-minute match); ties all get it. The awards are picked at random only at the end, never two from the same family:
    - Travel: Explorer (any means), Runner, Swimmer, Sailor, Rider, Climber, Hiker (height gone up and down)
    - Gathering: Miner, Lumberjack, Digger, Prospector (ores)
    - Fighting: Hunter, Monster Slayer
    - Survival: Daredevil (most deaths), Survivor (fewest, 5+ tasks done), Punching Bag (most damage)
    - Others: Stubborn (longest on one task), Hard Worker, Lightning (fastest task), Never Give Up (fewest skips, 5+ tasks), Late Bloomer (most points in the last 3 minutes), Rising Star (most places climbed in the last 5 minutes)
    - Worth half, rounded up, since they're easier to farm: Crafter, Glutton, Bunny, Sneaky, Brainiac (chat tasks), Fisher, Farmer, Trader, Hoarder, All-Rounder (most kinds of task)
- **Winning.** When time runs out, the most points wins, ties going to whoever reached that score first. The final standings, with each player's tasks done, stay up for 15 seconds.

## Stats, records and spectating

- **Progress.** On a task that counts something (items collected, blocks travelled, jumps, seconds held), the action bar starts with how far you are, e.g. `3/8 oak logs`. In an any-order Gauntlet the count is shown beside each task you have started on the sidebar instead.
- **Stats.** Matches and wins are counted per mode, for matches with at least two players that were played to the end. They are saved with the world.
- **Records.** The best Gauntlet time and Time Attack score are kept for each set of comparable settings: number of tasks, difficulty and layout for a Gauntlet, time limit and difficulty for Time Attack. Solo runs don't count. Time Attack scores are taken before the Bonus Awards. A new server record is announced to everyone at the end of the match, a personal best only to its player.
- **Fireworks** go off around the winner when the match ends. They hurt nobody.
- **Spectating.** Spectators get a [Watch a player] button in chat. The Quick Actions key (G by default) opens a Minute Rush menu with the same option, the task list, stats and settings. Minecraft hides the hotbar in spectator mode, so this can't be an item.

## Scoring extras

Only the first player to finish a task scores. On top of that:

- **Double point rounds** (settings book, on by default). About 15% of rounds with an Easy, Medium or Hard task are worth 2 points. Simple tasks never are. The next round's task is chosen (and kept hidden) when the break before it starts, so a double point round is announced ahead of time: a chat message with DOUBLE POINT in alternating gold and yellow, five quick bell rings, a yellow "DOUBLE POINTS round in Xs" bossbar and a title during the countdown. When it starts, the bells play again, the title reads DOUBLE POINTS and the bossbar stays yellow with a "2× POINTS" prefix.
- **Comeback help** (settings book, on by default). At the start of each round, if the player(s) in last place are 3 or more points behind the next-lowest score, they get Speed I and Haste I for that round and score 2 points if they win it. Players tied for last all get it. Everyone in the match counts, including players who are briefly disconnected; it never applies in a one-player match. Double points from a double point round and from comeback help don't stack: a win is worth at most 2 points.
- **Win streaks.** From 3 round wins in a row, the streak is announced after each win, and when another player wins a round, the end of the streak is announced too. Rounds that time out or are skipped don't break a streak. With PvP on, the player on the streak glows until someone else wins a round, including after they die and respawn. keepInventory is not turned on for this, so hunting the leader costs them their items.

The action bar shows the leader, your score and your place, for players who can't see the sidebar, e.g. `Leader: Alex - 7 | You: 3/10 - 2nd/4`, coloured by part (your place is gold when first and red when last). Tied players share a place, and more than two tied leaders are shown as a count. During a double point round it starts with a flashing `2×`, players getting comeback help see `Comeback 2×`, and a streak of 3 or more is added at the end, e.g. `| Alex on a 3-win streak`.

Every round begins with a short countdown. The task is shown in colored chat/title text, and the round winner and score are shown the same way without title fade-in. A sidebar scoreboard displays the current task, seconds remaining, and each player's match score. A bossbar mirrors the current task and timer. New rounds, countdowns, round wins, match wins, and timeouts provide sound feedback. Mob tasks accept either right-click/use or left-click/attack; the wording says "Use or hit any mob" to make that behavior explicit. `/minute-rush solo-start` uses this same countdown, task announcement, timeout, scoring, and reset lifecycle; it only relaxes the normal two-player start requirement.

Sound effects are sent directly to every active participant using vanilla Minecraft sound events and the master sound channel. Players must have their master volume enabled; client-side sound settings, mute controls, accessibility settings, or resource packs can still suppress vanilla sounds.

Singleplayer testing is explicit and does not change normal multiplayer rules. Run `/minute-rush solo-start` as the player, test the tasks normally, and use `/minute-rush solo-exit` to stop. A regular `/minute-rush start` still requires at least two players.

For parity with the older mod, the most useful input is its source repository or a zip containing source, `fabric.mod.json`, Gradle files, resources, data/config files, and any test world. If source is unavailable, provide a decompiled source archive plus configs and screenshots or a short video showing the intended round flow and task behavior. The JAR alone is enough for bytecode inspection, but it cannot reliably recover all labels, resource-driven task data, or intended UX.
