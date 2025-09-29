local npc = Npc(830, 1073)

local CHARIOT_PRICE = 50

local defaultDestinations = {
    {map = 1100, cell = 237},
    {map = 6015, cell = 165},
    {map = 1015, cell = 202},
    {map = 1010, cell = 226},
    {map = 7603, cell = 150},
    {map = 1578, cell = 143},
    {map = 1052, cell = 240},
    {map = 11862, cell = 253},
}

local attackedDestinations = {
    {map = 1100, cell = 237},
    {map = 6015, cell = 165},
    {map = 1015, cell = 202},
    {map = 1010, cell = 226},
    {map = 7603, cell = 150},
    {map = 1578, cell = 143},
    {map = 1052, cell = 240},
}

---@param p Player
---@param destinations table
local function teleportRandom(p, destinations)
    if #destinations == 0 then
        return
    end
    local dest = destinations[math.random(#destinations)]
    if not dest then
        return
    end
    p:sendAction(-1, 2, "6")
    p:teleport(dest.map, dest.cell)
    p:endDialog()
end

---@param p Player
---@param answer number
function npc:onTalk(p, answer)
    local mapId = p:mapID()

    if mapId == 10256 then
        if answer == 0 then
            p:ask(3534)
        end
        return
    elseif mapId == 10257 then
        if answer == 0 then
            p:ask(3535, {3113})
        elseif answer == 3113 then
            teleportRandom(p, attackedDestinations)
        end
        return
    end

    if answer == 0 then
        local responses = {3054}
        if p:kamas() >= CHARIOT_PRICE then
            table.insert(responses, 1, 3049)
        end
        p:ask(3454, responses)
    elseif answer == 3049 then
        if p:modKamas(-CHARIOT_PRICE) then
            teleportRandom(p, defaultDestinations)
        else
            local responses = {3054}
            p:ask(3454, responses)
        end
    elseif answer == 3054 then
        p:ask(3455, {3055})
    elseif answer == 3055 then
        p:ask(3456)
    end
end

RegisterNPCDef(npc)
