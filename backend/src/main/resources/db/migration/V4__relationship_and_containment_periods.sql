-- Feature 011, phase 2: periods on character relationships and location containment.
--
-- A period belongs to exactly one relationship: a link between elements, a character relationship
-- or a containment. It is deleted with it.
ALTER TABLE relationship_periods ADD COLUMN character_relationship_id BIGINT;
ALTER TABLE relationship_periods ADD COLUMN location_containment_id BIGINT;

ALTER TABLE relationship_periods ADD CONSTRAINT fk_periods_character_relationship
    FOREIGN KEY (character_relationship_id) REFERENCES character_relationships (id) ON DELETE CASCADE;
ALTER TABLE relationship_periods ADD CONSTRAINT uk_periods_character_relationship UNIQUE (character_relationship_id);
ALTER TABLE relationship_periods ADD CONSTRAINT fk_periods_location_containment
    FOREIGN KEY (location_containment_id) REFERENCES location_containment (id) ON DELETE CASCADE;
ALTER TABLE relationship_periods ADD CONSTRAINT uk_periods_location_containment UNIQUE (location_containment_id);

ALTER TABLE relationship_periods ADD CONSTRAINT ck_periods_one_owner CHECK (
    (CASE WHEN element_link_id IS NULL THEN 0 ELSE 1 END)
    + (CASE WHEN character_relationship_id IS NULL THEN 0 ELSE 1 END)
    + (CASE WHEN location_containment_id IS NULL THEN 0 ELSE 1 END) = 1);

-- A location can be inside another more than once, over different periods. Cycles are still refused
-- by the service, whatever the periods.
CREATE INDEX idx_location_containment_parent ON location_containment (parent_location_id);
ALTER TABLE location_containment DROP CONSTRAINT uk_location_containment;
