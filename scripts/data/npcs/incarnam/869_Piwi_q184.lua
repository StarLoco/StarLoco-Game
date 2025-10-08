local npc = Npc(869, 1212)

local questID = 184

--TODO: Lié à la quête 184
npc.gender = 1

npc.quests = {questID}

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
    local quest = QUESTS[questID]

    if quest:availableTo(p) then
        if answer == 0 or answer == 3265 then p:ask(3710, {3260, 3262})
        elseif answer == 3262 then p:ask(3724, {3269, 3265})
        elseif answer == 3269 or answer == 3260 then p:ask(3723, {3264, 3263})
        elseif answer == 3264 then p:endDialog()
        elseif answer == 3263 then p:ask(3725, {3266})
        elseif answer == 3266 then
            quest:startFor(p, self.id)
            p:endDialog()
        end
        return
    end

    if quest:ongoingFor(p) then
        if quest:tryCompleteBringItemObjectives(p, self.id) then
            p:ask(3722)
            return
        end
        p:ask(3712)
        return
    end

    if quest:finishedBy(p) then
        p:ask(3711)
        return
    end
end

RegisterNPCDef(npc)
