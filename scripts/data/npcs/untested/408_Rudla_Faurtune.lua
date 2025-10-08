local npc = Npc(408, 9016)

npc.colors = {15323913, 6385110, 2954003}

local function handleFarmerJobDialogue(p, answer)
    if answer == 0 then p:ask(30, {270, 272})
    elseif answer == 270 then p:ask(334, {271})
    elseif answer == 271 then
        if p:mapID() == 524 and p:tryLearnJob(FarmerJob) then
            p:ask(335)
        else
            p:ask(336)
        end
    elseif answer == 272 then
        if p:jobLevel(FarmerJob) == 0 then
            p:ask(338)
        else
            p:ask(337, {273})
        end
    elseif answer == 273 then
        p:ask(339)
    else
        return false
    end
    return true
end

---@param p Player
---@param answer number
function npc:onTalk(p, answer)
    if p:mapID() == 524 and handleFarmerJobDialogue(p, answer) then
        return
    end
    if answer == 0 then p:ask(1646, {1273}, "13450")
    elseif answer == 1273 then p:ask(366)
    end
end

RegisterNPCDef(npc)
