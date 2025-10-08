local npc = Npc(779, 30)

npc.accessories = {0, 0x1b28, 0x1b2a, 0, 0}

local function handleShoemakerJobDialogue(p, answer)
    if answer == 0 then p:ask(29, {81, 377, 326, 82})
    elseif answer == 81 then p:ask(85, {630})
    elseif answer == 630 then p:ask(690, {636})
    elseif answer == 636 then p:ask(693)
    elseif answer == 82 then p:ask(86)
    elseif answer == 326 then p:ask(408, {327, 328})
    elseif answer == 327 then
        if p:tryLearnJob(ShoemakerJob) then
            p:ask(335)
        else
            p:ask(336)
        end
    elseif answer == 328 then p:ask(409)
    elseif answer == 377 then p:ask(450, {378})
    elseif answer == 378 then p:ask(451)
    else
        return false
    end
    return true
end

---@param p Player
------@param answer number
function npc:onTalk(p, answer)
    if p:mapID() == 1057 and handleShoemakerJobDialogue(p, answer) then
        return
    end
    CanidaeDungeon:onTalkToGateKeeper(p, answer)
end

RegisterNPCDef(npc)
