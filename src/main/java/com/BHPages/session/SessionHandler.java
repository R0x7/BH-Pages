package com.BHPages.session;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import com.google.gson.reflect.TypeToken;
import net.runelite.client.RuneLite;

import javax.inject.Inject;
import java.io.*;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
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
    private Map<String, SavedGear> playerGear = new HashMap<>();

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
    }

    private void loadGear()
    {
        if (!gearFile.exists()) return;

        try (Reader reader = new InputStreamReader(new FileInputStream(gearFile), StandardCharsets.UTF_8))
        {
            Type type = new TypeToken<Map<String, SavedGear>>() {}.getType();
            Map<String, SavedGear> loaded = gson.fromJson(reader, type);
            if (loaded != null)
            {
                //files saved before the names were lower-cased are re-keyed here
                loaded.forEach((name, gear) ->
                {
                    if (gear != null && gear.valid())
                    {
                        playerGear.put(gearKey(name), gear);
                    }
                });
            }
        }
        catch (IOException | JsonParseException e)
        {
            log.error("failed to load BH-Pages gear data..", e);
        }
    }

    //null when the player's gear was never inspected
    public SavedGear getGearForPlayer(String playerName)
    {
        return playerGear.get(gearKey(playerName));
    }

    public void updateGear(String playerName, SavedGear gear)
    {
        playerGear.put(gearKey(playerName), gear);

        try (Writer writer = new OutputStreamWriter(new FileOutputStream(gearFile), StandardCharsets.UTF_8))
        {
            gson.toJson(playerGear, writer);
        }
        catch (IOException e)
        {
            log.error("failed to save BH-Pages gear data..", e);
        }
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
