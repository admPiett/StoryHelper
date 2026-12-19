-- Feature 012, phase 1: organizations, a new kind of story element (armies, governments, schools,
-- religious orders…). Like objects, they have no columns of their own yet; this is where those go.
-- No existing table changes: their series, books, chapters, links and mentions use the shared tables.
CREATE TABLE organizations (
    element_id  BIGINT PRIMARY KEY,
    kind        VARCHAR(20) NOT NULL DEFAULT 'ORGANIZATION',
    CONSTRAINT ck_organizations_kind CHECK (kind = 'ORGANIZATION'),
    CONSTRAINT fk_organizations_element FOREIGN KEY (element_id, kind)
        REFERENCES story_elements (id, kind) ON DELETE CASCADE
);
