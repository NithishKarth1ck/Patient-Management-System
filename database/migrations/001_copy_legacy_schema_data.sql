-- Run once in Neon SQL Editor as a database owner before switching to the monolith.
-- This preserves records from the former auth and patient schemas in the new public schema.
-- Take a backup/restore point first. The source schemas are deliberately left untouched.

DO $$
BEGIN
    IF to_regclass('auth.users') IS NOT NULL THEN
        EXECUTE $copy$
            INSERT INTO public.users (id, email, password, role, name)
            SELECT id, email, password, role, name
            FROM auth.users
            ON CONFLICT (email) DO NOTHING
        $copy$;
    END IF;

    IF to_regclass('patient.patients') IS NOT NULL THEN
        EXECUTE $copy$
            INSERT INTO public.patients
                (id, name, email, phone, address, date_of_birth, registered_date)
            SELECT
                id, name, email, phone, address, date_of_birth, registered_date
            FROM patient.patients
            ON CONFLICT (id) DO NOTHING
        $copy$;
    END IF;
END $$;
