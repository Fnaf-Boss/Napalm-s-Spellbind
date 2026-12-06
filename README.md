Napalm's Spellbind

Give your EasyNPC characters the ability to cast spells from Iron's Spells 'n Spellbooks.

Napalm's Spellbind is an add-on for Minecraft 1.21.1 that lets you equip EasyNPC characters with spell scrolls and have them use those spells automatically in combat and other situations.

Features

Five spell slots: assign scrolls to Offense, Defense, Escape, Support, and Summon.

Automatic casting: NPCs choose spells from their assigned slots based on the situation.

EasyNPC targeting: hostile spell targets follow the NPC's configured EasyNPC attack objectives and applicable ally/faction rules.

Adjustable search range: set the NPC's target search range from 1 to 128 blocks in the spell menu.

Saved loadouts: spell assignments are stored on the NPC and remain assigned after closing the menu.

Iron's spell effects: supported spells use Iron's Spells 'n Spellbooks casting behavior and effects, including cast sounds, particles, and channelled casts.

Napalm's Spellbind does not add a separate spell system or new spell scrolls. It lets compatible EasyNPC characters use scrolls from Iron's Spells 'n Spellbooks.

Requirements

For Minecraft 1.21.1:

NeoForge

EasyNPC

Iron's Spells 'n Spellbooks

The library mods required by those mods

Make sure you download versions made for Minecraft 1.21.1. The exact dependency versions are controlled by the mod's release metadata; check the release page if a dependency warning appears.

Installation

Install NeoForge for Minecraft 1.21.1.

Install EasyNPC, Iron's Spells 'n Spellbooks, and their required dependencies.

Download the Napalm's Spellbind .jar from the Releases page.

Put the .jar in your Minecraft instance's mods folder.

Launch the game.

Getting started

1. Give an NPC a Spell Binding Wand

You can craft the Spell Binding Wand using an amethyst shard, a stick, and a blaze rod.

For testing, you can also use:

/give @s npc_spellbind:spell_binding_wand

2. Open the NPC's spell menu

Hold the Spell Binding Wand and right-click an EasyNPC character. This opens that NPC's spell menu.

3. Assign spell scrolls

Place a scroll into the slot that matches its role:

Slot

What it is for

Offense

Spells used against valid hostile targets

Defense

Spells used to protect or recover the NPC

Escape

Spells used to get away from danger

Support

Spells used to help allies

Summon

Spells that call creatures to assist

Each slot only accepts scrolls assigned to its category. Not every spell is suitable for automatic NPC casting.

The scrolls are assigned to that NPC; you do not need to keep the wand equipped after setting them up.

4. Set the search range

Use the range field in the spell menu to choose how far the NPC searches for targets. The allowed range is 1–128 blocks.

5. Configure the NPC's targets

For offensive casting, configure the NPC's attack objectives in the EasyNPC Objectives tab. For example, choose an objective such as Attack Monster.

The mod uses EasyNPC's target rules rather than making the NPC attack every nearby entity. Faction and ally rules still matter, so check the NPC's EasyNPC configuration if it ignores a target.

Once the NPC has a suitable scroll and a valid situation to use it, it can cast automatically. Spell cooldowns and each spell's casting time still apply.

Troubleshooting

The NPC does not attack or cast at enemies

Check that the NPC has an appropriate attack objective in EasyNPC's Objectives tab.

Make sure the target is valid under the NPC's EasyNPC targeting and faction settings.

Check that the target is within the configured search range.

Confirm that the scroll is in the correct slot and is eligible for automatic casting.

Give the NPC time to finish its spell cooldown.

The wand does not open the menu

Make sure you are holding the Spell Binding Wand.

Right-click an EasyNPC character, not an ordinary entity.

A scroll will not fit in a slot

Each slot accepts only its own spell category. Try the slot that matches the scroll's role.

The game reports a missing dependency

Check that EasyNPC, Iron's Spells 'n Spellbooks, and their required libraries are installed in versions for Minecraft 1.21.1.

Compatibility

Minecraft: 1.21.1

Mod loader: NeoForge

Add-on version: 1.2.1

Issues and bug reports

When reporting a problem, include:

The Napalm's Spellbind version.

Your Minecraft and NeoForge versions.

The versions of EasyNPC and Iron's Spells 'n Spellbooks.

What you expected to happen and what happened instead.

logs/latest.log or a crash report, if the game produced one.

Please remove personal information from logs before posting them.

Credits

Napalm's Spellbind is an integration add-on for EasyNPC and Iron's Spells 'n Spellbooks. It depends on those mods and does not include their content.