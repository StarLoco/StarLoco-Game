local npcs = {
    {npcId = 1278, gfxId = 9218, diceRollSId = 94, chestOpenedSId = 98},
    {npcId = 1279, gfxId = 9219, diceRollSId = 95, chestOpenedSId = 99},
    {npcId = 1280, gfxId = 9220, diceRollSId = 96, chestOpenedSId = 100},
    {npcId = 1281, gfxId = 9221, diceRollSId = 97, chestOpenedSId = 101}
}

local TAILOR_MANUAL_ID = 966

local alloyAndStoneItems = {
    -- Alloys
    745,  -- Lingot d'Or
    746,  -- Ebonite
    747,  -- Aluminite
    748,  -- Magnésite
    749,  -- Bakélélite
    750,  -- Kouartz
    6457, -- Kriptonite
    6458, -- Kobalite
    7035, -- Pyrute
    7036, -- Rutile
    -- Precious stones
    315,  -- Diamant
    316,  -- Emeraude
    463,  -- Ambre
    464,  -- Ambre d'Abraknyde
    465,  -- Cristal
    466,  -- Saphir
    467,  -- Rubis
    918,  -- Ambre Ancestrale
    929,  -- Kristalite
    1575, -- Guildalogemme
    1660, -- Ambre d'Abraknyde Sombre
    1679, -- Pierre de Crystaloboule
    7026, -- Aigue-Marine
    7027, -- Topaze
    7028, -- Agathe
    7369, -- Ambre de Bambouto
    7370, -- Ambre de Bambouto Sacré
    8916, -- Ambre du Tynril
    8998, -- Pierre précieuse du Kimbo
    9941, -- Nacre
    -- Polished stones
    543,  -- Pierre de Diamant
    544,  -- Pierre d'Emeraude
    545,  -- Pierre de Cristal
    546,  -- Pierre de Saphir
    547,  -- Pierre de Rubis
    7023, -- Pierre d'Aigue-Marine
    7024, -- Pierre de Topaze
    7025, -- Pierre d'Agathe
    8729, -- Corail usé
    8731, -- Corail Magistral
    8732, -- Corail Kouraçao
    8733, -- Corail Malibout
    8734, -- Corail Passaoh
    8735, -- Corail Morito
    8736, -- Coeur de pierre poli
    8737, -- Boule polie
    9940  -- Nacre brute
}

---@param p Player
local function onChestOpened(p, succeed)
    if not succeed then
        return
    end
    p:teleport(1113, 199)
end

---@param p Player
local function onDiceRoll(chestOpenedSId)
    return function(p, succeed)
        if not succeed then
            return
        end
        p:modKamas(math.random(5000, 10000))
        p:addItem(TAILOR_MANUAL_ID)

        local stoneCount = math.random(1, 4)
        for _ = 1, stoneCount do
            local itemId = alloyAndStoneItems[math.random(#alloyAndStoneItems)]
            p:addItem(itemId)
        end
        p:sendInfoMsg(0, 207)
        p:startScenario(chestOpenedSId, "7001010000", onChestOpened)
    end
end

local function onTalk(diceRollSId, chestOpenedSId)
    ---@param p Player
    ---@param answer number
    return function(self, p, answer)
        if answer == 0 then
            p:ask(7674, {7695, 7696})
        elseif answer == 7695 then
            --p:pauseDialog()
            p:endDialog()
            p:startScenario(diceRollSId, "7001010000", onDiceRoll(chestOpenedSId))
        elseif answer == 7696 then
            p:teleport(1113, 199)
            p:endDialog()
        end
    end
end

for _, info in ipairs(npcs) do
    local npc = Npc(info.npcId, info.gfxId)
    npc.onTalk = onTalk(info.diceRollSId, info.chestOpenedSId)
    RegisterNPCDef(npc)
end
