-- Event links get roles (phase 3 of story elements). Before, an event's characters and locations
-- were all "LINKED": characters become participants, and locations the place the event happens at.

UPDATE element_links
SET role = 'PARTICIPANT'
WHERE role = 'LINKED'
  AND target_id IN (SELECT id FROM story_elements WHERE kind = 'CHARACTER');

UPDATE element_links
SET role = 'HAPPENS_AT'
WHERE role = 'LINKED'
  AND target_id IN (SELECT id FROM story_elements WHERE kind = 'LOCATION');
