package com.BHPages;

import javax.inject.Inject;
import javax.inject.Singleton;
import javax.swing.*;
import javax.swing.border.EmptyBorder;

import com.BHPages.session.SavedGear;
import com.BHPages.session.SessionHandler;
import com.google.common.annotations.VisibleForTesting;
import com.google.common.collect.ImmutableList;
import com.google.common.base.Strings;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.Experience;
import net.runelite.api.Item;
import net.runelite.api.ItemContainer;
import net.runelite.api.Player;
import net.runelite.api.Prayer;
import net.runelite.api.PlayerComposition;
import net.runelite.api.WorldView;
import net.runelite.api.kit.KitType;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.game.ItemManager;
import net.runelite.client.game.ItemEquipmentStats;
import net.runelite.client.game.ItemStats;
import net.runelite.client.game.SpriteManager;
import net.runelite.client.hiscore.*;

import static net.runelite.api.SpriteID.TAB_COMBAT;
import static net.runelite.client.hiscore.HiscoreSkill.*;


import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.FontManager;
import net.runelite.client.ui.components.IconTextField;
import net.runelite.client.util.ImageUtil;

import java.awt.*;
import java.awt.event.*;
import java.awt.image.BufferedImage;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.EnumSet;

import net.runelite.client.util.QuantityFormatter;
import net.runelite.client.util.Text;
import org.apache.commons.lang3.StringUtils;

@Slf4j
@Singleton
public class BHP_NotesPanel extends JPanel
{

    private final BHP_Plugin BHPplugin;
    private final BHP_Config BHPconfig;
    private final NameAutocompleter nameAutocompleter;
    private final HiscoreClient hiscoreClient;
    private final SessionHandler sessionHandler;
    //group to hold all the skill levels & cmb level
    private final SpriteManager spriteManager;
    private final Client client;
    private final ClientThread clientThread;
    private final ItemManager itemManager;

    //panel assets
    private final JPanel BHP_NotesPanel = new JPanel(new GridBagLayout());
    private final IconTextField opp_nameText;
    private final JButton opp_search_button;
    private final JTextArea notesEditor;
    private final JPanel totalPanel;
    private final JPanel statsPanel;
    private final JLabel surgePot;
    private final JLabel surgeDash;
    private final JLabel surgeNo;
    private final JLabel surgeYes;
    private final JLabel surgeYesBoost;
    private final JPanel minigamePanel;
    private final JPanel bosskcPanel;
    private final JComboBox<BHP_MaxHit.Ring> ringBox = new JComboBox<>(BHP_MaxHit.Ring.values());
    private final JComboBox<BHP_MaxHit.OffensivePrayer> prayerBox = new JComboBox<>(BHP_MaxHit.OffensivePrayer.MELEE_PRAYERS);
    private final JComboBox<BHP_MaxHit.OffensivePrayer> rangedPrayerBox = new JComboBox<>(BHP_MaxHit.OffensivePrayer.RANGED_PRAYERS);
    private final JComboBox<BHP_MaxHit.OffensivePrayer> magicPrayerBox = new JComboBox<>(BHP_MaxHit.OffensivePrayer.MAGIC_PRAYERS);
    private final JComboBox<BHP_MaxHit.Arrow> arrowBox = new JComboBox<>(BHP_MaxHit.Arrow.values());
    private final JComboBox<BHP_MaxHit.Bolt> boltBox = new JComboBox<>(BHP_MaxHit.Bolt.values());
    private final JComboBox<BHP_MaxHit.Spell> spellBox = new JComboBox<>(BHP_MaxHit.Spell.values());
    private final JComboBox<String> weaponBox = new JComboBox<>();
    private final JPanel maxHitPanel = new JPanel(new GridLayout(0, 1, 0, 5));
    private final JPanel maxHitResults = new JPanel(new GridBagLayout());

    //All indexed by BHP_MaxHit.MELEE / RANGED / MAGIC.
    //the opponent the levels and gear below belong to: the last name looked up, not what is being typed in the search bar
    private String lookedUp = "";
    //opponent strength, ranged and magic levels from the hiscores, -1 when unknown
    private final int[] oppLevel = {-1, -1, -1};
    //opponent attack level from the hiscores, for their melee accuracy. -1 when unknown
    private int oppAttack = -1;
    //your defence rolls against stab, slash, crush, ranged and magic, see readDefence(). null until you are logged in.
    private int[] defenceRolls;
    //the same as last read, only used on the client thread
    private int[] lastDefenceRolls;
    //your prayers that raise your defence, and the ones that raise your magic defence, with their percent (osrs wiki, Prayer)
    private static final Prayer[] DEFENCE_PRAYERS = {Prayer.THICK_SKIN, Prayer.ROCK_SKIN, Prayer.STEEL_SKIN, Prayer.CHIVALRY, Prayer.PIETY,
            Prayer.ZEAL, Prayer.RIGOUR, Prayer.AUGURY, Prayer.DEADEYE, Prayer.MYSTIC_VIGOUR};
    private static final int[] DEFENCE_PERCENT = {5, 10, 15, 20, 25, 25, 25, 25, 5, 5};
    private static final Prayer[] MAGIC_DEFENCE_PRAYERS = {Prayer.MYSTIC_WILL, Prayer.MYSTIC_LORE, Prayer.MYSTIC_MIGHT, Prayer.MYSTIC_VIGOUR, Prayer.AUGURY};
    private static final int[] MAGIC_DEFENCE_PERCENT = {5, 10, 15, 18, 25};
    //the opponent's visible gear: read by "Inspect gear", or the saved one from the last time they were inspected. null when neither.
    private SavedGear oppGear;
    //true while oppGear is the saved one and not what they are wearing now
    private boolean lastSeen;
    //this opponent's saved weapons by item name, at most the "Saved weapons per opponent" config
    private final Set<String> oppWeapons = new LinkedHashSet<>();
    //every weapon inspected or loaded this session, by item name. Used for the weapons BHP_MaxHit.Weapon doesn't have.
    private final Map<String, SavedGear> seenWeapons = new HashMap<>();
    //item stats of the weapons BHP_MaxHit.Weapon has, see loadWeaponStats()
    private final Map<BHP_MaxHit.Weapon, ItemEquipmentStats> weaponStats = new EnumMap<>(BHP_MaxHit.Weapon.class);

    //Runescape character usernames are limited to 12 chars
    int MAX_USERNAME_LENGTH = 12;

    //Making string scope bigger for cleaner code
    String autosaveMessage = "Click outside of the textbox to trigger AutoSave for your target notes!";

    // Not an enummap because we need null keys for combat
    private final Map<HiscoreSkill, JLabel> skillLabels = new HashMap<>();

    //the skills to show
    private static final List<HiscoreSkill> SKILLS = ImmutableList.of(
            ATTACK, HITPOINTS, MINING,
            STRENGTH, AGILITY, SMITHING,
            DEFENCE, HERBLORE, FISHING,
            RANGED, THIEVING, COOKING,
            PRAYER, CRAFTING, FIREMAKING,
            MAGIC, FLETCHING, WOODCUTTING,
            RUNECRAFT, SLAYER, FARMING,
            CONSTRUCTION, HUNTER, SAILING
    );

    //For the boss display panel, same order as hiscore
    private static final List<HiscoreSkill> BOSSES = ImmutableList.of(
            ABYSSAL_SIRE, ALCHEMICAL_HYDRA, AMOXLIATL,
            ARAXXOR, ARTIO, BARROWS_CHESTS,
            BRYOPHYTA, CALLISTO, CALVARION,
            CERBERUS, CHAMBERS_OF_XERIC, CHAMBERS_OF_XERIC_CHALLENGE_MODE,
            CHAOS_ELEMENTAL, CHAOS_FANATIC, COMMANDER_ZILYANA,
            CORPOREAL_BEAST, CRAZY_ARCHAEOLOGIST, DAGANNOTH_PRIME,
            DAGANNOTH_REX, DAGANNOTH_SUPREME, DERANGED_ARCHAEOLOGIST,
            DOOM_OF_MOKHAIOTL, DUKE_SUCELLUS, GENERAL_GRAARDOR,
            GIANT_MOLE, GROTESQUE_GUARDIANS, HESPORI,
            KALPHITE_QUEEN, KING_BLACK_DRAGON, KRAKEN,
            KREEARRA, KRIL_TSUTSAROTH, LUNAR_CHESTS,
            MIMIC, NEX, NIGHTMARE,
            PHOSANIS_NIGHTMARE, OBOR, PHANTOM_MUSPAH,
            SARACHNIS, SCORPIA, SCURRIUS,
            SKOTIZO, SOL_HEREDIT, SPINDEL,
            TEMPOROSS, THE_GAUNTLET, THE_CORRUPTED_GAUNTLET,
            THE_HUEYCOATL, THE_LEVIATHAN, THE_ROYAL_TITANS,
            THE_WHISPERER, THEATRE_OF_BLOOD, THEATRE_OF_BLOOD_HARD_MODE,
            THERMONUCLEAR_SMOKE_DEVIL, TOMBS_OF_AMASCUT, TOMBS_OF_AMASCUT_EXPERT,
            TZKAL_ZUK, TZTOK_JAD, VARDORVIS,
            VENENATIS, VETION, VORKATH,
            WINTERTODT, YAMA, ZALCANO,
            ZULRAH
    );

    /* The currently selected endpoint */
    private HiscoreEndpoint selectedEndPoint;

    /* Used to prevent users from switching endpoint tabs while the results are loading */
    private boolean loading = false;

    @Inject
    BHP_NotesPanel(Client client,
                   BHP_Plugin plugin,
                   BHP_Config config,
                   NameAutocompleter nameAutocompleter,
                   HiscoreClient hiscoreClient,
                   SessionHandler sessionHandler,
                   SpriteManager spriteManager,
                   ClientThread clientThread,
                   ItemManager itemManager )
    {
        this.client = client;
        this.clientThread = clientThread;
        this.itemManager = itemManager;
        this.BHPplugin = plugin;
        this.BHPconfig = config;
        this.nameAutocompleter = nameAutocompleter;
        this.hiscoreClient = hiscoreClient;
        this.sessionHandler = sessionHandler;
        this.spriteManager = spriteManager;

        setBorder(BorderFactory.createEmptyBorder(10, 0, 0, 0));
        setBackground(ColorScheme.DARK_GRAY_COLOR);
        setLayout(new GridBagLayout());

        GridBagConstraints c = new GridBagConstraints();

        c.insets = new Insets(0, 0, 10, 0);

        //player name / search bar
        opp_nameText = new IconTextField();
        opp_nameText.setIcon(IconTextField.Icon.SEARCH);
        opp_nameText.setPreferredSize(new Dimension(205,30));
        opp_nameText.setBackground(ColorScheme.DARKER_GRAY_COLOR);
        opp_nameText.setHoverBackgroundColor(ColorScheme.DARK_GRAY_HOVER_COLOR);
        opp_nameText.setMinimumSize(new Dimension(0, 30));
        opp_nameText.addActionListener(evt ->
        {
            String searchName = opp_nameText.getText();
            lookup(searchName);
        });
        opp_nameText.addMouseListener(new MouseAdapter()
        {
            @Override
            public void mouseClicked(MouseEvent e)
            {
                if(e.getClickCount() != 2)
                {
                    return;
                }

                Player localPlayer = client.getLocalPlayer();

                if(localPlayer != null)
                {
                    lookup(localPlayer.getName());
                }
            }
        });
        opp_nameText.addClearListener(() ->
        {
            opp_nameText.setIcon(IconTextField.Icon.SEARCH);
            opp_nameText.setEditable(true);

        });
        c.fill = GridBagConstraints.HORIZONTAL;
        c.weightx = 1;
        c.gridwidth = 2;
        c.gridx = 0;
        c.gridy = 0;
        add(opp_nameText, c);

        //search button to display players
        opp_search_button = new JButton("Search");
        opp_search_button.addActionListener(evt ->
        {
            String searchName = opp_nameText.getText();
            lookup(searchName);
        });
        c.weightx = 1;
        c.gridwidth = 2;
        c.fill = GridBagConstraints.HORIZONTAL;
        c.gridx = 0;
        c.gridy = 1;
        add(opp_search_button, c);

        notesEditor = new JTextArea();
        notesEditor.setForeground(Color.WHITE);
        notesEditor.setBackground(ColorScheme.DARKER_GRAY_COLOR);
        notesEditor.setLineWrap(true);
        notesEditor.setWrapStyleWord(true);
        notesEditor.setTabSize(2);
        notesEditor.setRows(7);
        notesEditor.addFocusListener(new FocusAdapter()
        {
            @Override
            public void focusGained(FocusEvent e)
            {
                String note = notesEditor.getText();
                if(note.equals(autosaveMessage))
                {
                    notesEditor.setForeground(Color.WHITE);
                    notesEditor.setText("");
                }
            }

            @Override
            public void focusLost(FocusEvent e)
            {
                String note = notesEditor.getText();
                String playerName = opp_nameText.getText();

                //ensure we aren't saving this message as the note
                if(note.equals(autosaveMessage)) return;

                if(!note.isEmpty() && !playerName.isEmpty())
                {
                    sessionHandler.updateNote(playerName, note);
                    postSaveMsg("[+]BH Pages: Note for " + playerName + " has been updated.");
                }
            }
        });
        c.weightx = 1;
        c.gridwidth = 2;
        c.fill = GridBagConstraints.HORIZONTAL;
        c.gridx = 0;
        c.gridy = 2;
        add(notesEditor, c);

        //Display total combat level and combined levels on acc.
        totalPanel = new JPanel();
        totalPanel.setLayout(new GridLayout(1, 2));
        totalPanel.setBackground(ColorScheme.DARKER_GRAY_COLOR);

        totalPanel.add(makeHiscorePanel(null)); //combat has no hiscore skill, referred to as null
        totalPanel.add(makeHiscorePanel(OVERALL)); //total level holder

        c.weightx = 1;
        c.gridwidth = 2;
        c.fill = GridBagConstraints.HORIZONTAL;
        c.gridx = 0;
        c.gridy = 3;
        add(totalPanel, c);

        // Panel that holds skill icons
        statsPanel = new JPanel();
        statsPanel.setLayout(new GridLayout(8, 3));
        statsPanel.setBackground(ColorScheme.DARKER_GRAY_COLOR);
        statsPanel.setBorder(new EmptyBorder(5, 0, 5, 0));

        // For each skill on the ingame skill panel, create a Label and add it to the UI
        for (HiscoreSkill skill : SKILLS)
        {
            JPanel panel = makeHiscorePanel(skill);
            statsPanel.add(panel);
        }

        c.weightx = 1;
        c.gridwidth = 2;
        c.fill = GridBagConstraints.HORIZONTAL;
        c.gridx = 0;
        c.gridy = 4;
        add(statsPanel, c);

        //Can use a Surge pot?
        surgePot = new JLabel("Can use Surge Potion?");
        c.weightx = 1;
        c.gridwidth = 1;
        c.fill = GridBagConstraints.HORIZONTAL;
        c.gridx = 0;
        c.gridy = 5;
        add(surgePot, c);

        //I draw all assets on screen with only dash visible on default state
        //easier to turn on and off with setVisible() true/false later on when lookup() runs.
        surgeDash = new JLabel("-", JLabel.CENTER);
        surgeDash.setForeground(Color.white);
        c.weightx = 1;
        c.gridwidth = 1;
        c.fill = GridBagConstraints.HORIZONTAL;
        c.gridx = 1;
        c.gridy = 5;
        add(surgeDash, c);

        surgeNo = new JLabel("No", JLabel.CENTER);
        surgeNo.setForeground(Color.red);
        surgeNo.setVisible(false);
        c.weightx = 1;
        c.gridwidth = 1;
        c.fill = GridBagConstraints.HORIZONTAL;
        c.gridx = 1;
        c.gridy = 5;
        add(surgeNo, c);

        surgeYes = new JLabel("Yes", JLabel.CENTER);
        surgeYes.setForeground(Color.green);
        surgeYes.setVisible(false);
        c.weightx = 1;
        c.gridwidth = 1;
        c.fill = GridBagConstraints.HORIZONTAL;
        c.gridx = 1;
        c.gridy = 5;
        add(surgeYes, c);

        surgeYesBoost = new JLabel("Yes (with boost)", JLabel.CENTER);
        surgeYesBoost.setForeground(Color.green);
        surgeYesBoost.setVisible(false);
        c.weightx = 1;
        c.gridwidth = 1;
        c.fill = GridBagConstraints.HORIZONTAL;
        c.gridx = 1;
        c.gridy = 5;
        add(surgeYesBoost, c);

        //panel to display LMS, BH Rouge (nontarget) & BH Hunter (target)
        minigamePanel = new JPanel();
        minigamePanel.setLayout(new GridLayout(0, 3));
        minigamePanel.setBackground(ColorScheme.DARKER_GRAY_COLOR);

        minigamePanel.add(makeHiscorePanel(LAST_MAN_STANDING));
        minigamePanel.add(makeHiscorePanel(BOUNTY_HUNTER_ROGUE));
        minigamePanel.add(makeHiscorePanel(BOUNTY_HUNTER_HUNTER));

        c.weightx = 1;
        c.gridwidth = 2;
        c.fill = GridBagConstraints.HORIZONTAL;
        c.gridx = 0;
        c.gridy = 6;
        add(minigamePanel, c);

        //max hit estimate: ring & prayer are not visible on other players so they are picked manually
        maxHitPanel.setBackground(ColorScheme.DARK_GRAY_COLOR);

        JButton inspectButton = new JButton("Inspect gear");
        inspectButton.setToolTipText("Reads your opponent's worn gear, they must be in range.");
        inspectButton.addActionListener(evt -> inspectGear());
        ringBox.addActionListener(evt -> updateMaxHit());
        prayerBox.setSelectedItem(BHP_MaxHit.OffensivePrayer.PIETY);
        prayerBox.addActionListener(evt -> updateMaxHit());

        maxHitPanel.add(inspectButton);
        maxHitPanel.add(ringBox);
        maxHitPanel.add(prayerBox);
        rangedPrayerBox.setSelectedItem(BHP_MaxHit.OffensivePrayer.RIGOUR);
        rangedPrayerBox.addActionListener(evt -> updateMaxHit());
        maxHitPanel.add(rangedPrayerBox);
        magicPrayerBox.setSelectedItem(BHP_MaxHit.OffensivePrayer.AUGURY);
        magicPrayerBox.addActionListener(evt -> updateMaxHit());
        maxHitPanel.add(magicPrayerBox);
        //ammo and spells can't be seen either. Worst case by default.
        arrowBox.setSelectedItem(BHP_MaxHit.Arrow.DRAGON);
        arrowBox.setToolTipText("Arrows for the bows in the max hit list. The magic shortbow fires amethyst arrows at best.");
        arrowBox.addActionListener(evt -> updateMaxHit());
        maxHitPanel.add(arrowBox);
        boltBox.setSelectedItem(BHP_MaxHit.Bolt.DRAGONSTONE);
        boltBox.setToolTipText("Bolts for the crossbows in the max hit list. All but the rune crossbow are assumed to fire the dragon bolt version. The hunters' crossbows fire their own bolts.");
        boltBox.addActionListener(evt -> updateMaxHit());
        maxHitPanel.add(boltBox);
        spellBox.setToolTipText("Spell for the magic weapons in the max hit list, with its base max hit.");
        spellBox.addActionListener(evt -> updateMaxHit());
        maxHitPanel.add(spellBox);

        weaponBox.setToolTipText("Add weapons to the max hit list. Remove them with the x next to their name.");
        updateWeaponBox();
        weaponBox.addActionListener(evt ->
        {
            Object picked = weaponBox.getSelectedItem();
            for (BHP_MaxHit.Weapon weapon : BHP_MaxHit.Weapon.values())
            {
                if (weapon.displayName.equals(picked)) //not the prompt, and not the box being rebuilt
                {
                    setListed(weapon, true);
                    return;
                }
            }
        });
        maxHitPanel.add(weaponBox);

        c.weightx = 1;
        c.gridwidth = 2;
        c.fill = GridBagConstraints.HORIZONTAL;
        c.gridx = 0;
        c.gridy = 7;
        add(maxHitPanel, c);

        maxHitResults.setBackground(ColorScheme.DARKER_GRAY_COLOR);
        updateMaxHit();
        c.gridy = 8;
        add(maxHitResults, c);

        bosskcPanel = new JPanel();
        bosskcPanel.setLayout(new GridLayout(0, 3));
        bosskcPanel.setBackground(ColorScheme.DARKER_GRAY_COLOR);
        bosskcPanel.setVisible(false); // set to invisible unless config changed.

        // For each boss on the ingame boss panel, create a Label and add it to the UI
        for (HiscoreSkill skill : BOSSES)
        {
            JPanel panel = makeHiscorePanel(skill);
            bosskcPanel.add(panel);
        }

        c.weightx = 1;
        c.gridwidth = 2;
        c.fill = GridBagConstraints.HORIZONTAL;
        c.gridx = 0;
        c.gridy = 9;
        add(bosskcPanel, c);


        addInputKeyListener(nameAutocompleter);
    }

    void shutdown()
    {
        removeInputKeyListener(nameAutocompleter);
    }
//asset functions

    public void lookup(String username)
    {
        opp_nameText.setText(username); //set the username in cases where playername is from BH chat message

        String cleanUsername = sanitize(username); //sanitize bad characters from the name before note search
        String note = sessionHandler.getNoteForPlayer(cleanUsername);
        if(note.isEmpty())
        {
            notesEditor.setForeground(Color.GRAY);
            notesEditor.setText(autosaveMessage);
        }
        else
        {
            notesEditor.setForeground(Color.WHITE);
            notesEditor.setText(note);
        }
        lookup();
    }

    private void lookup()
    {
        final String lookup = sanitize(opp_nameText.getText());

        if(Strings.isNullOrEmpty(lookup))
        {
            return;
        }

        if(lookup.length() > MAX_USERNAME_LENGTH)
        {
            opp_nameText.setIcon(IconTextField.Icon.ERROR);
            loading = false;
            return;
        }

        repaint();

        opp_nameText.setEditable(false);
        opp_nameText.setIcon(IconTextField.Icon.LOADING_DARKER);
        loading = true;

        for (Map.Entry<HiscoreSkill, JLabel> entry : skillLabels.entrySet())
        {
            HiscoreSkill skill = entry.getKey();
            JLabel label = entry.getValue();
            HiscoreSkillType skillType = skill == null ? HiscoreSkillType.SKILL : skill.getType();

            label.setText(pad("--", skillType));
            label.setToolTipText(skill == null ? "Combat" : skill.getName());
        }

        //new opponent: forget the last one's levels and gear, and bring back this one's gear from the last time they were inspected
        lookedUp = lookup;
        loadWeaponStats();
        Arrays.fill(oppLevel, -1);
        oppAttack = -1;
        oppWeapons.clear();
        oppGear = null;
        List<SavedGear> saved = sessionHandler.getGearForPlayer(lookup, maxSavedWeapons());
        if (!saved.isEmpty())
        {
            showGear(saved, true);
            maxHitResults.setToolTipText("<html>Their gear from the last time you inspected them.<br>Press Inspect gear when they are in range to read what they wear now.</html>");
        }
        else
        {
            maxHitResults.setToolTipText(null);
            updateMaxHit();
        }

        //set endpoint to normal (change later?)
        selectedEndPoint = HiscoreEndpoint.NORMAL;

        hiscoreClient.lookupAsync(lookup, selectedEndPoint).whenCompleteAsync((result, ex) ->
                SwingUtilities.invokeLater(() ->
                {
                    if (!sanitize(opp_nameText.getText()).equals(lookup))
                    {
                        // search has changed in the meantime
                        return;
                    }

                    if (result == null || ex != null)
                    {
                        if (ex != null)
                        {
                            postSaveMsg("Error fetching Hiscore data " + ex.getMessage());
                        }

                        opp_nameText.setIcon(IconTextField.Icon.ERROR);
                        opp_nameText.setEditable(true);
                        loading = false;
                        return;
                    }

                    //successful player search
                    opp_nameText.setIcon(IconTextField.Icon.SEARCH);
                    opp_nameText.setEditable(true);
                    loading = false;

                    applyHiscoreResult(result);
                }));

    }

    private void applyHiscoreResult(HiscoreResult result)
    {
        assert SwingUtilities.isEventDispatchThread();
        repaint();

        nameAutocompleter.addToSearchHistory(result.getPlayer().toLowerCase());

        //unranked skills come back as level 1 with -1 exp
        Skill strength = result.getSkill(STRENGTH);
        Skill ranged = result.getSkill(RANGED);
        oppLevel[BHP_MaxHit.MELEE] = strength.getExperience() == -1L ? -1 : strength.getLevel();
        oppLevel[BHP_MaxHit.RANGED] = ranged.getExperience() == -1L ? -1 : ranged.getLevel();
        Skill magic = result.getSkill(MAGIC);
        oppLevel[BHP_MaxHit.MAGIC] = magic.getExperience() == -1L ? -1 : magic.getLevel();
        Skill attack = result.getSkill(ATTACK);
        oppAttack = attack.getExperience() == -1L ? -1 : attack.getLevel();
        updateMaxHit();

        for (Map.Entry<HiscoreSkill, JLabel> entry : skillLabels.entrySet())
        {
            HiscoreSkill skill = entry.getKey();
            JLabel label = entry.getValue();
            Skill s;

            if (skill == null)
            {
                if (result.getPlayer() != null)
                {
                    int combatLevel = Experience.getCombatLevel(
                            result.getSkill(ATTACK).getLevel(),
                            result.getSkill(STRENGTH).getLevel(),
                            result.getSkill(DEFENCE).getLevel(),
                            result.getSkill(HITPOINTS).getLevel(),
                            result.getSkill(MAGIC).getLevel(),
                            result.getSkill(RANGED).getLevel(),
                            result.getSkill(PRAYER).getLevel()
                    );
                    label.setText(Integer.toString(combatLevel));
                }
            }
            else if ((s = result.getSkill(skill)) != null)
            {
                final long exp = s.getExperience();
                final boolean isSkill = skill.getType() == HiscoreSkillType.SKILL;
                int level = -1;

                int herbLevel = result.getSkill(HERBLORE).getLevel();

                surgeDash.setVisible(false);

                if(herbLevel >= 81)
                {
                    surgeNo.setVisible(false);
                    surgeYesBoost.setVisible(false);
                    surgeYes.setVisible(true);
                }
                else if(herbLevel >= 77)
                {
                    surgeNo.setVisible(false);
                    surgeYes.setVisible(false);
                    surgeYesBoost.setVisible(true);
                }
                else
                {
                    surgeYes.setVisible(false);
                    surgeYesBoost.setVisible(false);
                    surgeNo.setVisible(true);
                }

                if (BHPconfig.virtualLevels() && isSkill && exp > -1L)
                {
                    level = Experience.getLevelForXp((int) exp);
                }
                else if (!isSkill || exp != -1L)
                {
                    // for skills, level is only valid if exp is not -1
                    // otherwise level is always valid
                    level = s.getLevel();
                }

                if (level != -1)
                {
                    label.setText(pad(formatLevel(level), skill.getType()));
                }
            }

            label.setToolTipText(detailsHtml(result, skill));
        }
    }

    //Sums the strength, ranged strength, magic damage and attack bonuses of the opponent's visible gear. The client only knows it while they are rendered (in range).
    //What was read is saved for the opponent, like their note.
    private void inspectGear()
    {
        final String playerName = lookedUp;
        final String name = Text.toJagexName(playerName);
        loadWeaponStats();

        clientThread.invoke(() ->
        {
            PlayerComposition composition = null;
            WorldView worldView = client.getTopLevelWorldView();
            if (worldView != null)
            {
                for (Player player : worldView.players())
                {
                    if (player.getName() != null && Text.toJagexName(player.getName()).equalsIgnoreCase(name))
                    {
                        composition = player.getPlayerComposition();
                        break;
                    }
                }
            }

            if (composition == null)
            {
                SwingUtilities.invokeLater(() ->
                {
                    //what was read or loaded before stays listed
                    updateMaxHit();
                    ((JLabel) maxHitResults.getComponent(0)).setText(oppGear == null ? "Opponent not in range" : "Not in range");
                });
                return;
            }

            final int[] gear = new int[3];
            final int[] weapon = new int[3];
            final int[] shield = new int[3];
            final int[][] attack = new int[3][5]; //all the gear, the weapon, the shield
            String wielded = "Unarmed";
            int weaponStyle = BHP_MaxHit.MELEE;
            boolean twoHanded = false;
            StringBuilder details = new StringBuilder("<html>Gear (strength / ranged strength / magic damage):<br>");
            for (KitType kitType : KitType.values())
            {
                int itemId = composition.getEquipmentId(kitType);
                if (itemId == -1)
                {
                    continue;
                }

                ItemStats stats = itemManager.getItemStats(itemId);
                ItemEquipmentStats equipment = stats == null ? null : stats.getEquipment();
                int[] item = equipment == null ? new int[3] : bonuses(equipment);
                int[] itemAttack = equipment == null ? new int[5] : attackBonuses(equipment);
                for (int type = 0; type < 5; type++)
                {
                    attack[0][type] += itemAttack[type];
                }
                if (kitType == KitType.WEAPON || kitType == KitType.SHIELD)
                {
                    attack[kitType == KitType.WEAPON ? 1 : 2] = itemAttack;
                }
                String itemName = client.getItemDefinition(itemId).getName();
                for (int style = 0; style < 3; style++)
                {
                    gear[style] += item[style];
                    if (kitType == KitType.WEAPON)
                    {
                        weapon[style] = item[style];
                    }
                    else if (kitType == KitType.SHIELD)
                    {
                        shield[style] = item[style];
                    }
                }
                if (kitType == KitType.WEAPON)
                {
                    wielded = itemName;
                    if (equipment != null)
                    {
                        int meleeAttack = Math.max(equipment.getAstab(), Math.max(equipment.getAslash(), equipment.getAcrush()));
                        weaponStyle = BHP_MaxHit.styleOf(meleeAttack, equipment.getArange(), equipment.getAmagic());
                        twoHanded = equipment.isTwoHanded();
                    }
                }
                details.append(String.format("%s (%+d / %+d / %s%%)<br>", itemName, item[BHP_MaxHit.MELEE], item[BHP_MaxHit.RANGED], item[BHP_MaxHit.MAGIC] / 10f));
            }
            details.append("<br>Hit is a normal attack, Spec is the special attack: one hit/all hits when it<br>")
                    .append("lands more than once, +N is extra damage (bolt effect, blood sacrifice, bleed).<br>")
                    .append("Listed weapons replace their current one, two-handed ones also drop the shield.<br>")
                    .append("Assumes a super combat, ranging potion or saturated heart, and the highest hitting style.<br>")
                    .append("Arrows, bolts and the spell are the ones picked above. The magic shortbow fires<br>")
                    .append("amethyst arrows at best, crossbows other than the rune crossbow fire the dragon<br>")
                    .append("bolt version and the ballista dragon javelins. Magic weapons cast the picked spell.<br>")
                    .append("The hunters' crossbows fire their own best bolts: moonlight antler or long kebbit bolts.<br>")
                    .append("Ruby bolts only add damage when 20% of your hitpoints beats the max hit, 121 hitpoints assumed.<br>")
                    .append("The last weapons you inspected on this opponent stay listed and are saved with their last<br>")
                    .append("gear for the next time you look them up, how many is set in the plugin config.<br>")
                    .append("The x takes a weapon off the list, the + saves a listed weapon for this opponent.<br>")
                    .append("A weapon the plugin has no rules for gets its own stats<br>")
                    .append("and no special attack.<br>")
                    .append("The soulreaper axe assumes 5 stacks. Set effects and burns are not included.<br>")
                    .append("<br>The % is their chance to hit you, with the gear, prayers and levels you have right now.<br>")
                    .append("It assumes their accurate style and the prayer picked above. For a weapon that hits<br>")
                    .append("more than once it is the chance of each hit, for claws the chance that any of them lands.<br>")
                    .append("Gear you inspected before the % was added needs to be inspected again.</html>");

            final SavedGear inspected = new SavedGear(wielded, weaponStyle, twoHanded, gear, weapon, shield, attack);
            SwingUtilities.invokeLater(() ->
            {
                maxHitResults.setToolTipText(details.toString());
                showGear(sessionHandler.updateGear(playerName, inspected, maxSavedWeapons()), false);
            });
        });
    }

    //the config is a number typed by the user, anything under 1 would leave nothing to list
    private int maxSavedWeapons()
    {
        return Math.max(1, BHPconfig.maxSavedWeapons());
    }

    //Lists the max hits for the opponent's saved gear, most recent first: the first one was just inspected,
    //or is the last one of an opponent who isn't in view yet. The others are only listed for their weapon.
    private void showGear(List<SavedGear> gears, boolean saved)
    {
        oppGear = gears.get(0);
        lastSeen = saved;
        oppWeapons.clear();
        for (SavedGear gear : gears)
        {
            seenWeapons.put(gear.getWeaponName(), gear);
            if (!gear.getWeaponName().equals("Unarmed"))
            {
                oppWeapons.add(gear.getWeaponName());
            }
        }
        updateMaxHit();
    }

    //strength, ranged strength and magic damage (in tenths of a percent) of an item, indexed by style
    private static int[] bonuses(ItemEquipmentStats equipment)
    {
        return new int[]{equipment.getStr(), equipment.getRstr(), Math.round(equipment.getMdmg() * 10)};
    }

    //stab, slash, crush, ranged and magic attack of an item
    private static int[] attackBonuses(ItemEquipmentStats equipment)
    {
        return new int[]{equipment.getAstab(), equipment.getAslash(), equipment.getAcrush(), equipment.getArange(), equipment.getAmagic()};
    }

    //Called every game tick, on the client thread: your defence changes with your gear, prayers, potions and brews
    void readDefence()
    {
        int[] bonus = new int[5];
        ItemContainer worn = client.getItemContainer(net.runelite.api.gameval.InventoryID.WORN);
        if (worn != null)
        {
            for (Item item : worn.getItems())
            {
                ItemStats stats = item.getId() > 0 ? itemManager.getItemStats(item.getId()) : null;
                ItemEquipmentStats equipment = stats == null ? null : stats.getEquipment();
                if (equipment != null)
                {
                    bonus[0] += equipment.getDstab();
                    bonus[1] += equipment.getDslash();
                    bonus[2] += equipment.getDcrush();
                    bonus[3] += equipment.getDrange();
                    bonus[4] += equipment.getDmagic();
                }
            }
        }

        int[] rolls = BHP_MaxHit.defenceRolls(
                client.getBoostedSkillLevel(net.runelite.api.Skill.DEFENCE), client.getBoostedSkillLevel(net.runelite.api.Skill.MAGIC),
                activePercent(DEFENCE_PRAYERS, DEFENCE_PERCENT), activePercent(MAGIC_DEFENCE_PRAYERS, MAGIC_DEFENCE_PERCENT), bonus);
        if (!Arrays.equals(rolls, lastDefenceRolls))
        {
            lastDefenceRolls = rolls;
            SwingUtilities.invokeLater(() ->
            {
                defenceRolls = rolls;
                updateMaxHit();
            });
        }
    }

    //the percent of the one you have on, only one prayer of each list can be
    private int activePercent(Prayer[] prayers, int[] percent)
    {
        for (int i = 0; i < prayers.length; i++)
        {
            if (client.isPrayerActive(prayers[i]))
            {
                return percent[i];
            }
        }
        return 0;
    }

    //Reads the item stats of the weapons in BHP_MaxHit.Weapon. Item stats are only safe to read on the client thread and RuneLite
    //downloads them when it starts, so this runs at every lookup and inspect until they are all there. Their rows read "?" until then.
    private void loadWeaponStats()
    {
        if (weaponStats.size() == BHP_MaxHit.Weapon.values().length)
        {
            return;
        }

        clientThread.invokeLater(() ->
        {
            if (client.getGameState().ordinal() < GameState.LOGIN_SCREEN.ordinal())
            {
                return false; //the game cache isn't loaded yet, try again
            }

            Map<BHP_MaxHit.Weapon, ItemEquipmentStats> loaded = new EnumMap<>(BHP_MaxHit.Weapon.class);
            for (BHP_MaxHit.Weapon weapon : BHP_MaxHit.Weapon.values())
            {
                ItemStats stats = itemManager.getItemStats(weapon.itemId);
                if (stats != null && stats.getEquipment() != null)
                {
                    loaded.put(weapon, stats.getEquipment());
                }
            }
            SwingUtilities.invokeLater(() ->
            {
                weaponStats.putAll(loaded);
                updateMaxHit();
            });
            return true;
        });
    }

    //The weapons the user has listed. A weapon that was renamed or removed since it was saved comes back from the config as null.
    private Set<BHP_MaxHit.Weapon> listedWeapons()
    {
        Set<BHP_MaxHit.Weapon> listed = EnumSet.noneOf(BHP_MaxHit.Weapon.class);
        for (BHP_MaxHit.Weapon weapon : BHPconfig.maxHitWeapons())
        {
            if (weapon != null)
            {
                listed.add(weapon);
            }
        }
        return listed;
    }

    private void setListed(BHP_MaxHit.Weapon weapon, boolean list)
    {
        Set<BHP_MaxHit.Weapon> listed = listedWeapons();
        if (list ? listed.add(weapon) : listed.remove(weapon))
        {
            BHPconfig.maxHitWeapons(listed);
        }

        updateWeaponBox();
        updateMaxHit();
    }

    //Only offers the weapons that aren't listed yet, a listed one is removed from its row in the max hit list
    private void updateWeaponBox()
    {
        Set<BHP_MaxHit.Weapon> listed = listedWeapons();

        weaponBox.removeAllItems();
        weaponBox.addItem("Add weapon...");
        for (BHP_MaxHit.Weapon weapon : BHP_MaxHit.Weapon.values())
        {
            if (!listed.contains(weapon))
            {
                weaponBox.addItem(weapon.displayName);
            }
        }
    }

    //Rebuilds the max hit list: their current weapon first, then the weapons the user listed and this opponent's own
    private void updateMaxHit()
    {
        maxHitResults.removeAll();

        if (oppGear == null)
        {
            addMaxHitRow("Max hit: --", "", "");
        }
        else
        {
            addMaxHitRow(lastSeen ? "Last seen" : "Weapon", "Hit", "Spec");

            String weaponName = oppGear.getWeaponName();
            BHP_MaxHit.Weapon wielded = BHP_MaxHit.Weapon.named(weaponName);
            if (wielded != null)
            {
                addWeaponRow(weaponName, wielded);
            }
            else
            {
                addOtherRow(weaponName);
            }

            Set<BHP_MaxHit.Weapon> listed = listedWeapons();
            for (String name : oppWeapons)
            {
                BHP_MaxHit.Weapon weapon = BHP_MaxHit.Weapon.named(name);
                if (weapon != null)
                {
                    listed.add(weapon);
                }
            }
            for (BHP_MaxHit.Weapon weapon : BHP_MaxHit.Weapon.values())
            {
                if (weapon != wielded && listed.contains(weapon))
                {
                    addWeaponRow(weapon.displayName, weapon);
                }
            }
            for (String name : oppWeapons)
            {
                if (BHP_MaxHit.Weapon.named(name) == null && !name.equals(weaponName))
                {
                    addOtherRow(name);
                }
            }
        }

        maxHitResults.revalidate();
        maxHitResults.repaint();
    }

    //always assume the opponent has a potion (or heart) running
    private int boosted(int style)
    {
        return boosted(style, oppLevel[style]);
    }

    private static int boosted(int style, int level)
    {
        return style == BHP_MaxHit.MELEE ? BHP_MaxHit.superCombat(level)
                : style == BHP_MaxHit.RANGED ? BHP_MaxHit.rangingPotion(level)
                : BHP_MaxHit.saturatedHeart(level);
    }

    private int prayerPercent(int style)
    {
        return prayer(style).strengthPercent;
    }

    private BHP_MaxHit.OffensivePrayer prayer(int style)
    {
        JComboBox<BHP_MaxHit.OffensivePrayer> prayers = style == BHP_MaxHit.MELEE ? prayerBox : style == BHP_MaxHit.RANGED ? rangedPrayerBox : magicPrayerBox;
        return prayers.getItemAt(prayers.getSelectedIndex());
    }

    //" 62%": the opponent's chance to hit you with a weapon of these attack bonuses, or with its special attack when special is given.
    //Empty when turned off or unknown: gear saved before its attack bonuses were, your defence not read yet, or a level not on the hiscores.
    private String chance(int style, int[] weaponAttack, boolean twoHanded, BHP_MaxHit.Weapon special)
    {
        int level = style == BHP_MaxHit.MELEE ? oppAttack : oppLevel[style];
        int[][] attack = oppGear.getAttack();
        if (!BHPconfig.hitChance() || attack == null || weaponAttack == null || defenceRolls == null || level < 1)
        {
            return "";
        }

        int type = BHP_MaxHit.attackType(style, weaponAttack);
        int bonus = attack[0][type] - attack[1][type] - (twoHanded ? attack[2][type] : 0) + weaponAttack[type]
                + ringBox.getItemAt(ringBox.getSelectedIndex()).attack[type];
        int attackRoll = BHP_MaxHit.attackRoll(style, boosted(style, level), prayer(style).attackPercent, bonus);
        double chance = special == null
                ? BHP_MaxHit.hitChance(attackRoll, defenceRolls[type])
                : special.specialChance(attackRoll, defenceRolls[type]);
        return " " + Math.round(chance * 100) + "%";
    }

    //The opponent's gear bonus with their weapon (and shield, for a two-handed weapon) swapped for one with the given bonus
    private int bonusWith(int style, int bonus, boolean twoHanded)
    {
        return oppGear.getGear()[style] - oppGear.getWeapon()[style] - (twoHanded ? oppGear.getShield()[style] : 0) + bonus
                + ringBox.getItemAt(ringBox.getSelectedIndex()).bonus[style];
    }

    private void addWeaponRow(String name, BHP_MaxHit.Weapon weapon)
    {
        int style = weapon.style;
        ItemEquipmentStats stats = weaponStats.get(weapon);
        boolean current = name.equals(oppGear.getWeaponName());
        String savedName = current ? name : oppWeapons.stream().filter(n -> BHP_MaxHit.Weapon.named(n) == weapon).findFirst().orElse(null);
        //the x takes a saved weapon off this opponent's list, or else a listed one off yours
        Runnable remove = current && !lastSeen ? null
                : savedName != null ? () -> removeSaved(savedName)
                : () -> setListed(weapon, false);
        Runnable add = savedName == null && stats != null && maxSavedWeapons() > 1 ? () -> addSaved(weapon, stats) : null;
        if (stats == null || oppLevel[style] < 1)
        {
            addMaxHitRow(name, "?", "", remove, add); //item stats not loaded yet, or level not on the hiscores
            return;
        }

        int boosted = boosted(style);
        int prayer = prayerPercent(style);
        int bonus = bonusWith(style, bonuses(stats)[style], stats.isTwoHanded());
        BHP_MaxHit.Arrow arrow = arrowBox.getItemAt(arrowBox.getSelectedIndex());
        BHP_MaxHit.Bolt bolt = boltBox.getItemAt(boltBox.getSelectedIndex());
        BHP_MaxHit.Spell spell = spellBox.getItemAt(spellBox.getSelectedIndex());

        int[] attack = attackBonuses(stats);
        String special = weapon.special(boosted, bonus, prayer, arrow, bolt, spell);
        addMaxHitRow(name, weapon.hit(boosted, bonus, prayer, arrow, bolt, spell) + chance(style, attack, stats.isTwoHanded(), null),
                special.isEmpty() ? "" : special + chance(style, attack, stats.isTwoHanded(), weapon), remove, add);
    }

    //Saves a listed weapon for this opponent, as a swap into their current gear
    private void addSaved(BHP_MaxHit.Weapon weapon, ItemEquipmentStats stats)
    {
        SavedGear added = oppGear.swap(weapon.displayName, weapon.style, stats.isTwoHanded(), bonuses(stats),
                oppGear.getAttack() == null ? null : attackBonuses(stats));
        showGear(sessionHandler.addGear(lookedUp, added, maxSavedWeapons()), lastSeen);
    }

    private void removeSaved(String weaponName)
    {
        List<SavedGear> left = sessionHandler.removeGear(lookedUp, weaponName, maxSavedWeapons());
        if (left.isEmpty())
        {
            oppGear = null;
            oppWeapons.clear();
            maxHitResults.setToolTipText(null);
            updateMaxHit();
        }
        else
        {
            showGear(left, lastSeen);
        }
    }

    //A weapon BHP_MaxHit.Weapon doesn't have: worked out from its own item stats, with no special attack
    private void addOtherRow(String name)
    {
        SavedGear seen = seenWeapons.get(name);
        int style = seen.getWeaponStyle();
        Runnable remove = name.equals(oppGear.getWeaponName()) && !lastSeen ? null : () -> removeSaved(name);
        //a thrown weapon (knives, darts, throwing axes) is its own ammo: one-handed with a ranged strength of its own
        //shortcut: the ammo of any other unlisted ranged weapon is unknown so it gets no number, add it to BHP_MaxHit.Weapon to do better
        boolean thrown = !seen.isTwoHanded() && seen.getWeapon()[BHP_MaxHit.RANGED] > 0;
        if (style == BHP_MaxHit.RANGED && !thrown || oppLevel[style] < 1)
        {
            addMaxHitRow(name, "?", "", remove, null);
            return;
        }

        int bonus = bonusWith(style, seen.getWeapon()[style], seen.isTwoHanded());
        int hit = style == BHP_MaxHit.MAGIC
                ? spellBox.getItemAt(spellBox.getSelectedIndex()).maxHit(bonus + prayerPercent(style) * 10)
                : BHP_MaxHit.maxHit(boosted(style), bonus, prayerPercent(style));
        int[] attack = seen.getAttack() == null ? null : seen.getAttack()[1];
        addMaxHitRow(name, hit + chance(style, attack, seen.isTwoHanded(), null), "", remove, null);
    }

    private void addMaxHitRow(String name, String hit, String special)
    {
        addMaxHitRow(name, hit, special, null, null);
    }

    //remove: what this row's x does, add: what its + does (save the weapon for this opponent), null for no button
    private void addMaxHitRow(String name, String hit, String special, Runnable remove, Runnable add)
    {
        GridBagConstraints c = new GridBagConstraints();
        c.gridy = maxHitResults.getComponentCount() / 4;
        c.insets = new Insets(2, 4, 2, 0);

        //one cell for both buttons keeps every row at four components
        JPanel buttons = new JPanel(new GridLayout(1, 0));
        buttons.setOpaque(false);
        if (remove != null)
        {
            buttons.add(rowButton("x", "Remove " + name + " from the list", ColorScheme.PROGRESS_ERROR_COLOR, remove));
        }
        if (add != null)
        {
            buttons.add(rowButton("+", "Save " + name + " to this opponent's weapons", ColorScheme.PROGRESS_COMPLETE_COLOR, add));
        }
        maxHitResults.add(buttons, c);

        c.insets = new Insets(2, 4, 2, 4);
        c.fill = GridBagConstraints.HORIZONTAL;
        c.weightx = 1;

        JLabel nameLabel = new JLabel(name);
        //a long weapon name must not widen the panel, GridBagLayout collapses every row to its minimum size when it doesn't fit
        Dimension nameSize = new Dimension(0, nameLabel.getPreferredSize().height);
        nameLabel.setPreferredSize(nameSize);
        nameLabel.setMinimumSize(nameSize);
        maxHitResults.add(nameLabel, c);

        c.weightx = 0;
        maxHitResults.add(new JLabel(hit, JLabel.RIGHT), c);
        maxHitResults.add(new JLabel(special, JLabel.RIGHT), c);
    }

    private static JButton rowButton(String text, String tooltip, Color color, Runnable action)
    {
        JButton button = new JButton(text);
        button.setToolTipText(tooltip);
        button.setForeground(color);
        button.setMargin(new Insets(0, 0, 0, 0));
        button.setBorderPainted(false);
        button.setContentAreaFilled(false);
        button.addActionListener(evt -> action.run());
        return button;
    }

    private JPanel makeHiscorePanel(HiscoreSkill skill)
    {
        HiscoreSkillType skillType = skill == null ? HiscoreSkillType.SKILL : skill.getType();

        JLabel label = new JLabel();
        label.setToolTipText(skill == null ? "Combat" : skill.getName());
        label.setFont(FontManager.getRunescapeSmallFont());
        label.setText(pad("--", skillType));

        spriteManager.getSpriteAsync(skill == null ? TAB_COMBAT : skill.getSpriteId(), 0, (sprite) ->
                SwingUtilities.invokeLater(() ->
                {
                    // Icons are all 25x25 or smaller, so they're fit into a 25x25 canvas to give them a consistent size for
                    // better alignment. Further, they are then scaled down to 20x20 to not be overly large in the panel.
                    final BufferedImage scaledSprite = ImageUtil.resizeImage(ImageUtil.resizeCanvas(sprite, 25, 25), 20, 20);
                    label.setIcon(new ImageIcon(scaledSprite));
                }));

        boolean totalLabel = skill == OVERALL || skill == null; //overall or combat
        label.setIconTextGap(totalLabel ? 10 : 4);

        JPanel skillPanel = new JPanel();
        skillPanel.setBackground(ColorScheme.DARKER_GRAY_COLOR);
        skillPanel.setBorder(new EmptyBorder(2, 0, 2, 0));
        skillLabels.put(skill, label);
        skillPanel.add(label);

        return skillPanel;
    }

    void addInputKeyListener(KeyListener l)
    {
        this.opp_nameText.addKeyListener(l);
    }

    void removeInputKeyListener(KeyListener l)
    {
        this.opp_nameText.removeKeyListener(l);
    }

    private String detailsHtml(HiscoreResult result, HiscoreSkill skill)
    {
        String openingTags = "<html><body style = 'padding: 5px;color:#989898'>";
        String closingTags = "</html><body>";

        String content = "";

        if (skill == null)
        {
            double combatLevel = Experience.getCombatLevelPrecise(
                    result.getSkill(ATTACK).getLevel(),
                    result.getSkill(STRENGTH).getLevel(),
                    result.getSkill(DEFENCE).getLevel(),
                    result.getSkill(HITPOINTS).getLevel(),
                    result.getSkill(MAGIC).getLevel(),
                    result.getSkill(RANGED).getLevel(),
                    result.getSkill(PRAYER).getLevel()
            );

            double combatExperience = result.getSkill(ATTACK).getExperience()
                    + result.getSkill(STRENGTH).getExperience() + result.getSkill(DEFENCE).getExperience()
                    + result.getSkill(HITPOINTS).getExperience() + result.getSkill(MAGIC).getExperience()
                    + result.getSkill(RANGED).getExperience() + result.getSkill(PRAYER).getExperience();

            content += "<p><span style = 'color:white'>Combat</span></p>";
            content += "<p><span style = 'color:white'>Exact Combat Level:</span> " + QuantityFormatter.formatNumber(combatLevel) + "</p>";
            content += "<p><span style = 'color:white'>Experience:</span> " + QuantityFormatter.formatNumber(combatExperience) + "</p>";
        }
        else
        {
            switch (skill)
            {
                case CLUE_SCROLL_ALL:
                {
                    content += "<p><span style = 'color:white'>Clues</span></p>";
                    content += buildClueLine(result, "All", CLUE_SCROLL_ALL);
                    content += buildClueLine(result, "Beginner", CLUE_SCROLL_BEGINNER);
                    content += buildClueLine(result, "Easy", CLUE_SCROLL_EASY);
                    content += buildClueLine(result, "Medium", CLUE_SCROLL_MEDIUM);
                    content += buildClueLine(result, "Hard", CLUE_SCROLL_HARD);
                    content += buildClueLine(result, "Elite", CLUE_SCROLL_ELITE);
                    content += buildClueLine(result, "Master", CLUE_SCROLL_MASTER);
                    break;
                }
                case BOUNTY_HUNTER_ROGUE:
                case BOUNTY_HUNTER_HUNTER:
                case PVP_ARENA_RANK:
                case LAST_MAN_STANDING:
                case SOUL_WARS_ZEAL:
                case RIFTS_CLOSED:
                case COLOSSEUM_GLORY:
                case COLLECTIONS_LOGGED:
                {
                    content += buildMinigameTooltip(result.getSkill(skill), skill);
                    break;
                }
                case LEAGUE_POINTS:
                {
                    Skill leaguePoints = result.getSkill(LEAGUE_POINTS);
                    String rank = (leaguePoints.getRank() == -1) ? "Unranked" : QuantityFormatter.formatNumber(leaguePoints.getRank());
                    content += "<p><span style = 'color:white'>League Points</span></p>";
                    content += "<p><span style = 'color:white'>Rank:</span> " + rank + "</p>";
                    if (leaguePoints.getLevel() > -1)
                    {
                        content += "<p><span style = 'color:white'>Points:</span> " + QuantityFormatter.formatNumber(leaguePoints.getLevel()) + "</p>";
                    }
                    break;
                }
                case OVERALL:
                {
                    Skill requestedSkill = result.getSkill(skill);
                    String rank = (requestedSkill.getRank() == -1) ? "Unranked" : QuantityFormatter.formatNumber(requestedSkill.getRank());
                    String exp = (requestedSkill.getExperience() == -1L) ? "Unranked" : QuantityFormatter.formatNumber(requestedSkill.getExperience());
                    content += "<p><span style = 'color:white'>" + skill.getName() + "</span></p>";
                    content += "<p><span style = 'color:white'>Rank:</span> " + rank + "</p>";
                    content += "<p><span style = 'color:white'>Experience:</span> " + exp + "</p>";
                    break;
                }
                default:
                {
                    if (skill.getType() == HiscoreSkillType.BOSS)
                    {
                        String rank = "Unranked";
                        String lvl = null;
                        Skill requestedSkill = result.getSkill(skill);
                        if (requestedSkill != null)
                        {
                            if (requestedSkill.getRank() > -1)
                            {
                                rank = QuantityFormatter.formatNumber(requestedSkill.getRank());
                            }
                            if (requestedSkill.getLevel() > -1)
                            {
                                lvl = QuantityFormatter.formatNumber(requestedSkill.getLevel());
                            }
                        }

                        content += "<p><span style = 'color:white'>Boss:</span> " + skill.getName() + "</p>";
                        content += "<p><span style = 'color:white'>Rank:</span> " + rank + "</p>";
                        if (lvl != null)
                        {
                            content += "<p><span style = 'color:white'>KC:</span> " + lvl + "</p>";
                        }
                    }
                    else
                    {
                        Skill requestedSkill = result.getSkill(skill);
                        final long experience = requestedSkill.getExperience();

                        String rank = (requestedSkill.getRank() == -1) ? "Unranked" : QuantityFormatter.formatNumber(requestedSkill.getRank());
                        String exp = (experience == -1L) ? "Unranked" : QuantityFormatter.formatNumber(experience);
                        String remainingXp;
                        if (experience == -1L)
                        {
                            remainingXp = "Unranked";
                        }
                        else
                        {
                            int currentLevel = Experience.getLevelForXp((int) experience);
                            remainingXp = (currentLevel + 1 <= Experience.MAX_VIRT_LEVEL) ? QuantityFormatter.formatNumber(Experience.getXpForLevel(currentLevel + 1) - experience) : "0";
                        }

                        content += "<p><span style = 'color:white'>Skill:</span> " + skill.getName() + "</p>";
                        content += "<p><span style = 'color:white'>Rank:</span> " + rank + "</p>";
                        content += "<p><span style = 'color:white'>Experience:</span> " + exp + "</p>";
                        content += "<p><span style = 'color:white'>Remaining XP:</span> " + remainingXp + "</p>";
                    }
                    break;
                }
            }
        }

        // Add a html progress bar to the hover information
        if (skill != null && skill.getType() == HiscoreSkillType.SKILL)
        {
            long experience = result.getSkill(skill).getExperience();
            if (experience >= 0)
            {
                int currentXp = (int) experience;
                int currentLevel = Experience.getLevelForXp(currentXp);
                int xpForCurrentLevel = Experience.getXpForLevel(currentLevel);
                int xpForNextLevel = currentLevel + 1 <= Experience.MAX_VIRT_LEVEL ? Experience.getXpForLevel(currentLevel + 1) : -1;

                double xpGained = currentXp - xpForCurrentLevel;
                double xpGoal = xpForNextLevel != -1 ? xpForNextLevel - xpForCurrentLevel : 100;
                int progress = (int) ((xpGained / xpGoal) * 100f);

                // had to wrap the bar with an empty div, if i added the margin directly to the bar, it would mess up
                content += "<div style = 'margin-top:3px'>"
                        + "<div style = 'background: #070707; border: 1px solid #070707; height: 6px; width: 100%;'>"
                        + "<div style = 'height: 6px; width: " + progress + "%; background: #dc8a00;'>"
                        + "</div>"
                        + "</div>"
                        + "</div>";
            }
        }

        return openingTags + content + closingTags;
    }

    private static String buildMinigameTooltip(Skill s, HiscoreSkill hiscoreSkill)
    {
        String rank = (s.getRank() == -1) ? "Unranked" : QuantityFormatter.formatNumber(s.getRank());
        String content = "";
        content += "<p><span style = 'color:white'>" + hiscoreSkill.getName() + "</span></p>";
        content += "<p><span style = 'color:white'>Rank:</span> " + rank + "</p>";
        if (s.getLevel() > -1)
        {
            content += "<p><span style = 'color:white'>Score:</span> " + QuantityFormatter.formatNumber(s.getLevel()) + "</p>";
        }
        return content;
    }

    private static String buildClueLine(HiscoreResult result, String name, HiscoreSkill skill)
    {
        Skill sk = result.getSkill(skill);
        String count = sk.getLevel() == -1
                ? "0"
                : QuantityFormatter.formatNumber(sk.getLevel());
        String rank = sk.getRank() == -1
                ? "Unranked"
                : QuantityFormatter.formatNumber(sk.getRank());
        return "<p><span style = 'color:white'>" + name + ":</span> " + count + " <span style = 'color:white'>Rank:</span> " + rank + "</p>";
    }

    private static String sanitize(String lookup)
    {
        return lookup
                .replace('\u00A0', ' ');
    }

    @VisibleForTesting
    static String formatLevel(int level)
    {
        if (level < 10000)
        {
            return Integer.toString(level);
        }
        else
        {
            return (level / 1000) + "k";
        }
    }

    private static String pad(String str, HiscoreSkillType type)
    {
        // Left pad label text to keep labels aligned
        int pad = type == HiscoreSkillType.BOSS ? 4 : 2;
        return StringUtils.leftPad(str, pad);
    }


    private void postSaveMsg(String msg)
    {
        BHPplugin.chatGameMessage(msg);
    }

    public void showMaxHitPanel(boolean option)
    {
        maxHitPanel.setVisible(option);
        maxHitResults.setVisible(option);

        //GridLayout keeps a gap for hidden components, so the pickers of hidden combat styles are taken out instead
        boolean melee = BHPconfig.showMelee(), ranged = BHPconfig.showRanged(), magic = BHPconfig.showMagic();
        boolean[] shown = {melee, ranged, magic, ranged, ranged, magic};
        JComboBox<?>[] boxes = {prayerBox, rangedPrayerBox, magicPrayerBox, arrowBox, boltBox, spellBox};
        int index = 2; //after the inspect button and ring box
        for (int i = 0; i < boxes.length; i++)
        {
            maxHitPanel.remove(boxes[i]);
            if (shown[i])
            {
                maxHitPanel.add(boxes[i], index++);
            }
        }
        maxHitPanel.revalidate();
        maxHitPanel.repaint();
        updateMaxHit(); //the hit chance may have been turned on or off
    }

    public void showBossPanel(Boolean option)
    {
        if(option)
        {
            bosskcPanel.setVisible(true);
        }
        else
        {
            bosskcPanel.setVisible(false);
        }
    }
}
