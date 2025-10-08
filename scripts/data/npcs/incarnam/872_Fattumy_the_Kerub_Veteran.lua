local npc = Npc(872, 1207)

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
---@param answer number
function npc:onTalk(p, answer)
    if p:mapID() == 1057 and handleShoemakerJobDialogue(p, answer) then
        return
    end
    if answer == 0 then p:ask(3731, {3352, 3279, 3278})
    elseif answer == 3352 then p:ask(3821)
    elseif answer == 3279 then p:ask(3735)
    elseif answer == 3278 then p:ask(3734, {3280, 3287})
    elseif answer == 3280 then p:ask(3736, {3286})
    elseif answer == 3286 then
        p:endDialog()
        p:teleport(10302, 296)
    elseif answer == 3287 then p:endDialog()
    end
end

RegisterNPCDef(npc)
