-- 1. Secret TOTP per punt. VALORS DE DEMOSTRACIÓ: substituir-los abans de publicar.
ALTER TABLE donation_points ADD COLUMN secret VARCHAR(128);
UPDATE donation_points SET secret = 'demo-secret-punt-' || id || '-not-for-production';
ALTER TABLE donation_points ALTER COLUMN secret SET NOT NULL;
ALTER TABLE donation_points ADD CONSTRAINT donation_points_secret_length CHECK (length(secret) >= 20);

-- 2. La donació es valida amb el codi: ja no hi ha persona validadora. Es treuen els dos CHECK
--    que lligaven validated i validator_id (els noms són generats, es cerquen pel contingut).
DO $$
DECLARE c record;
BEGIN
    FOR c IN SELECT conname FROM pg_constraint
             WHERE conrelid = 'donations'::regclass AND contype = 'c'
               AND pg_get_constraintdef(oid) LIKE '%validated%'
    LOOP
        EXECUTE format('ALTER TABLE donations DROP CONSTRAINT %I', c.conname);
    END LOOP;
END $$;
ALTER TABLE donations ADD COLUMN validated_at TIMESTAMP WITH TIME ZONE;
UPDATE donations SET validated_at = created_at WHERE validated;
ALTER TABLE donations ADD CONSTRAINT donations_validated_at_check CHECK (NOT validated OR validated_at IS NOT NULL);
