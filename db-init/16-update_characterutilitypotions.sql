DELETE FROM `objectsactions`
WHERE (template = 10860 AND type = '36' AND args = 'Empty effect')
   OR (template = 10861 AND type = '37' AND args = 'Empty effect')
   OR (template = 10862 AND type = '11' AND args = 'Empty effect');

-- Insert the new three rows
INSERT INTO `objectsactions` (template, type, args) VALUES
                                                        (10860, '901', ''),
                                                        (10861, '902', ''),
                                                        (10862, '11', '');