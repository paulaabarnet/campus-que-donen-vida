-- «Dill-div» no és una abreviatura catalana; s'escriu el text sencer.
UPDATE donation_points
SET schedule = replace(schedule, 'Dill-div,', 'De dilluns a divendres,')
WHERE schedule LIKE 'Dill-div,%';
