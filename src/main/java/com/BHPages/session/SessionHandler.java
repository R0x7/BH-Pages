package com.BHPages.session;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonParseException;
import com.google.gson.reflect.TypeToken;
import net.runelite.client.RuneLite;

import javax.inject.Inject;
import java.io.*;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Collections;
import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class SessionHandler
{
    private static final String FILE_NAME = "player_notes.json";
    private final File notesFile;
    private final Gson gson;
    private Map<String, String> playerNotes = new HashMap<>();
    private static final String GEAR_FILE_NAME = "player_gear.json";
    private final File gearFile;
    //most recent first
    private final Map<String, List<SavedGear>> playerGear = new HashMap<>();
    private static final String PICKS_FILE_NAME = "player_picks.json";
    private final File picksFile;
    //the ring and prayers picked for a player in the max hit estimate, by picker
    private Map<String, Map<String, String>> playerPicks = new HashMap<>();

    private static final Logger log = LoggerFactory.getLogger(SessionHandler.class);

    @Inject
    public SessionHandler(Gson gson)
    {
        this.gson = gson;

        File pluginDir = new File(RuneLite.RUNELITE_DIR, "bhpages");
        if (!pluginDir.exists())
        {
            pluginDir.mkdirs();
        }

        this.notesFile = new File(pluginDir, FILE_NAME);
        loadNotes(); // Load on init

        this.gearFile = new File(pluginDir, GEAR_FILE_NAME);
        loadGear();

        this.picksFile = new File(pluginDir, PICKS_FILE_NAME);
        loadPicks();
    }

    private void loadPicks()
    {
        if (!picksFile.exists()) return;

        try (Reader reader = new InputStreamReader(new FileInputStream(picksFile), StandardCharsets.UTF_8))
        {
            Type type = new TypeToken<Map<String, Map<String, String>>>() {}.getType();
            Map<String, Map<String, String>> loaded = gson.fromJson(reader, type);
            if (loaded != null)
            {
                playerPicks = loaded;
            }
        }
        catch (IOException | JsonParseException e)
        {
            log.error("failed to load BH-Pages picks data..", e);
        }
    }

    //What was last picked for the player in each max hit picker, by picker. Empty when nothing was.
    public Map<String, String> getPicksForPlayer(String playerName)
    {
        return playerPicks.getOrDefault(gearKey(playerName), Collections.emptyMap());
    }

    public void updatePick(String playerName, String picker, String picked)
    {
        playerPicks.computeIfAbsent(gearKey(playerName), name -> new HashMap<>()).put(picker, picked);

        try (Writer writer = new OutputStreamWriter(new FileOutputStream(picksFile), StandardCharsets.UTF_8))
        {
            gson.toJson(playerPicks, writer);
        }
        catch (IOException e)
        {
            log.error("failed to save BH-Pages picks data..", e);
        }
    }

    private void loadGear()
    {
        if (!gearFile.exists()) return;

        try (Reader reader = new InputStreamReader(new FileInputStream(gearFile), StandardCharsets.UTF_8))
        {
            Type type = new TypeToken<Map<String, JsonElement>>() {}.getType();
            Map<String, JsonElement> loaded = gson.fromJson(reader, type);
            if (loaded != null)
            {
                //files saved before the names were lower-cased are re-keyed here
                for (Map.Entry<String, JsonElement> entry : loaded.entrySet())
                {
                    List<SavedGear> saved = SavedGear.load(gson, entry.getValue());
                    if (!saved.isEmpty())
                    {
                        playerGear.put(gearKey(entry.getKey()), saved);
                    }
                }
            }
        }
        catch (IOException | JsonParseException e)
        {
            log.error("failed to load BH-Pages gear data..", e);
        }
    }

    //The player's last max different weapons, most recent first. Empty when their gear was never inspected.
    public List<SavedGear> getGearForPlayer(String playerName, int max)
    {
        List<SavedGear> saved = playerGear.getOrDefault(gearKey(playerName), Collections.emptyList());
        return new ArrayList<>(saved.subList(0, Math.min(max, saved.size())));
    }

    //Returns what is now saved for the player
    public List<SavedGear> updateGear(String playerName, SavedGear gear, int max)
    {
        playerName = gearKey(playerName);
        return saveGear(playerName, SavedGear.remember(playerGear.getOrDefault(playerName, Collections.emptyList()), gear, max), max);
    }

    //A weapon added by hand to the player's saved gear, their current gear stays first. Returns what is now saved for the player.
    public List<SavedGear> addGear(String playerName, SavedGear gear, int max)
    {
        playerName = gearKey(playerName);
        return saveGear(playerName, SavedGear.add(playerGear.get(playerName), gear, max), max);
    }

    //Takes a weapon off the player's saved gear. Returns what is now saved for the player, maybe nothing.
    public List<SavedGear> removeGear(String playerName, String weaponName, int max)
    {
        playerName = gearKey(playerName);
        List<SavedGear> updated = new ArrayList<>(playerGear.getOrDefault(playerName, Collections.emptyList()));
        updated.removeIf(gear -> gear.getWeaponName().equals(weaponName));
        return saveGear(playerName, updated, max);
    }

    private List<SavedGear> saveGear(String playerName, List<SavedGear> updated, int max)
    {
        playerGear.put(playerName, updated);
        //a lowered limit also shrinks what was saved for everyone else
        playerGear.replaceAll((name, saved) -> saved.size() > max ? new ArrayList<>(saved.subList(0, max)) : saved);

        try (Writer writer = new OutputStreamWriter(new FileOutputStream(gearFile), StandardCharsets.UTF_8))
        {
            gson.toJson(playerGear, writer);
        }
        catch (IOException e)
        {
            log.error("failed to save BH-Pages gear data..", e);
        }
        return updated;
    }

    public void loadNotes()
    {
        if (!notesFile.exists()) return;

        try (Reader reader = new InputStreamReader(new FileInputStream(notesFile), StandardCharsets.UTF_8))
        {
            Type type = new TypeToken<Map<String, String>>() {}.getType();
            Map<String, String> rawNotes = gson.fromJson(reader, type);

            boolean changed = false;
            Map<String, String> cleaned = new HashMap<>();

            for (Map.Entry<String, String> entry : rawNotes.entrySet())
            {
                String rawName = entry.getKey();
                String rawNote = entry.getValue();

                String cleanName = sanitize(rawName);
                String cleanNote = sanitizeNote(rawNote);

                if (cleaned.containsKey(cleanName))
                {
                    String existingNote = cleaned.get(cleanName);

                    // Merge if note is different and not already part of the current one
                    if (!existingNote.equals(cleanNote) && !cleanNote.isEmpty())
                    {
                        if (!existingNote.toLowerCase().contains(cleanNote.toLowerCase()))
                        {
                            String mergedNote = existingNote + " --- " + cleanNote;
                            cleaned.put(cleanName, mergedNote);
                            changed = true;
                        }
                    }
                }
                else
                {
                    cleaned.put(cleanName, cleanNote);
                    if (!cleanName.equals(rawName) || !cleanNote.equals(rawNote))
                    {
                        changed = true;
                    }
                }
            }

            this.playerNotes = cleaned;

            if (changed)
            {
                saveNotes(); // Re-save fixed file
            }
        }
        catch (IOException e)
        {
            log.error("failed to load BH-Pages database data..", e);
        }
    }


    public void saveNotes()
    {
        try (Writer writer = new OutputStreamWriter(new FileOutputStream(notesFile), StandardCharsets.UTF_8))
        {
            gson.toJson(playerNotes, writer);
        }
        catch (IOException e)
        {
            log.error("failed to save BH-Pages database data..", e);
        }
    }

    //is it a good idea to provide this without read-only? its the entire database.
    public Map<String, String> getAllNotes()
    {
        return new HashMap<>(playerNotes);
    }

    //read only version, just names, no notes
    public Set<String> getSavedPlayerNames()
    {
        return Collections.unmodifiableSet(playerNotes.keySet());
    }

    public String getNoteForPlayer(String playerName)
    {
        return playerNotes.getOrDefault(playerName, "");
    }

    //Gear is saved under the lower-cased name: a target is assigned as "Zezima" but searched for as "zezima"
    public static String gearKey(String playerName)
    {
        return sanitize(playerName).toLowerCase(Locale.ROOT);
    }

    private static String sanitize(String input)
    {
        if (input == null)
        {
            return "";
        }

        return input
                .replace('\uFFFD', ' ')             // Replace the replacement character with a space
                .replace('\u00A0', ' ')             // Replace non-breaking spaces with regular space
                .replaceAll("[^-A-Za-z0-9_ ]", "")     // Keep "-" char, A-Z, a-z, 0-9, underscore and spaces only
                .replaceAll("\\s{2,}", " ")          // Collapse multiple spaces into a single space
                .trim();
    }

    private String sanitizeNote(String note)
    {
        if (note == null)
        {
            return "";
        }

        return note
                .replace('\u00A0', ' ')   // Replace non-breaking space
                .replaceAll("[\\p{C}&&[^\\n\\t]]", "") // Remove control characters
                //.replaceAll("\\p{C}", "") // Remove control characters
                .trim();
    }


    public void updateNote(String playerName, String note)
    {
        playerName = sanitize(playerName);
        note = sanitizeNote(note);

        if (note.isEmpty())
        {
            playerNotes.remove(playerName);
        }
        else
        {
            playerNotes.put(playerName, note);
        }

        saveNotes();
    }

}
