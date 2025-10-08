local npc = Npc(871, 81)

local questID = 186

npc.gender = 1
npc.colors = {16777215, 16737555, 14635481}
npc.accessories = {4241, 7921, 0, 1728, 0}
npc.customArtwork = 9094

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
        if answer == 0 then p:ask(3726, {3268, 3267})
        elseif answer == 3268 or answer == 3271 then p:endDialog()
        elseif answer == 3267 then p:ask(3727, {3270, 3271})
        elseif answer == 3270 then p:ask(3728, {3272})
        elseif answer == 3272 then
            quest:startFor(p, self.id)
            p:endDialog()
        end
        return
    end
end

RegisterNPCDef(npc)
