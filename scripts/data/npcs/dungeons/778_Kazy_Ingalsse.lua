local npc = Npc(778, 9032)

local dungeonKeyId = 8142
local dungeonDestination = {9528, 462}
local dungeonDestination2 = {9529, 422}

local function handleSmithJobDialogue(p, answer)
    if answer == 0 then p:ask(39, {362})
    elseif answer == 362 then p:ask(421, {345, 384, 343, 344, 342})
    elseif answer == 345 then p:ask(425, {349})
    elseif answer == 349 then
        if p:tryLearnJob(HammerSmithJob) then
            p:ask(335)
        else
            p:ask(336)
        end
    elseif answer == 384 then p:ask(456, {385})
    elseif answer == 385 then
        if p:tryLearnJob(AxeSmithJob) then
            p:ask(335)
        else
            p:ask(336)
        end
    elseif answer == 343 then p:ask(423, {346})
    elseif answer == 346 then
        if p:tryLearnJob(DaggerSmithJob) then
            p:ask(335)
        else
            p:ask(336)
        end
    elseif answer == 344 then p:ask(424, {348})
    elseif answer == 348 then
        if p:tryLearnJob(ShovelSmithJob) then
            p:ask(335)
        else
            p:ask(336)
        end
    elseif answer == 342 then p:ask(422, {347})
    elseif answer == 347 then
        if p:tryLearnJob(SwordSmithJob) then
            p:ask(335)
        else
            p:ask(336)
        end
    else
        return false
    end
    return true
end

---@param p Player
---@param answer number
function npc:onTalk(p, answer)
    if p:mapID() == 1066 and handleSmithJobDialogue(p, answer) then
        return
    end

    local hasDungeonKey = p:getItem(dungeonKeyId)
    local hasKeyChain = hasKeyChainFor(p, dungeonKeyId)
    local showKeyResponse = 2798
    local showKeyResponse2 = 2799
    local showKeyChainResponse = 6629
    local showKeyChainResponse2 = 6630

    if answer == 0 then
        local responses = {}

        if hasDungeonKey then
            table.insert(responses, showKeyResponse)
            table.insert(responses, showKeyResponse2)
        end

        table.insert(responses, 2800)

        if hasKeyChain then
            table.insert(responses, showKeyChainResponse)
            table.insert(responses, showKeyChainResponse2)
        end
        p:ask(3176, responses)
    elseif answer == showKeyResponse then
        if hasDungeonKey then
            p:consumeItem(dungeonKeyId, 1)
            p:teleport(dungeonDestination[1], dungeonDestination[2])
            p:endDialog()
        end
    elseif answer == showKeyChainResponse then
        if hasKeyChain then
            useKeyChainFor(p, dungeonKeyId)
            p:teleport(dungeonDestination[1], dungeonDestination[2])
            p:endDialog()
        end
    elseif answer == showKeyResponse2 then
        if hasDungeonKey then
            p:consumeItem(dungeonKeyId, 1)
            p:teleport(dungeonDestination2[1], dungeonDestination2[2])
            p:endDialog()
        end
    elseif answer == showKeyChainResponse2 then
        if hasKeyChain then
            useKeyChainFor(p, dungeonKeyId)
            p:teleport(dungeonDestination2[1], dungeonDestination2[2])
            p:endDialog()
        end
    elseif answer == 2800 then
        p:teleport(9530, 90)
        p:endDialog()
    end
end

RegisterNPCDef(npc)
