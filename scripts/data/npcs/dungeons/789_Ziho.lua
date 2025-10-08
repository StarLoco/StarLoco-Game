local npc = Npc(789, 70)

npc.accessories = {0, 8287, 8286, 0, 0}

local sanctuaryKeyId = 8342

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

    local hasDungeonKey = p:getItem(sanctuaryKeyId) or hasKeyChainFor(p, sanctuaryKeyId)
    local showKeyResponse = 2876
    if p:mapID() == 9638 then
        if answer == 0 then
            local responses = hasDungeonKey and {showKeyResponse, 2877, 2878} or {2877, 2878}
            p:ask(3236, responses)
        elseif answer == 2877 then p:ask(3237, {2882})
        elseif answer == 2882 then p:ask(3242, {2883})
        elseif answer == 2883 then p:ask(3242, {2887})
        elseif answer == 2887 then p:ask(3247, {2888})
        elseif answer == 2888 then p:ask(3248, {2889})
        elseif answer == 2889 then p:ask(3249, {2890})
        elseif answer == 2890 then p:ask(3250, {2891})
        elseif answer == 2891 then p:ask(3251, {2892})
        elseif answer == 2892 then p:ask(3252)
        elseif answer == 2878 then p:ask(3238, {2879})
        elseif answer == 2879 then p:ask(3238, {2880})
        elseif answer == 2880 then p:ask(3240, {2881})
        elseif answer == 2881 then p:ask(3241)
        elseif answer == 2876 then
            p:teleport(9822, 89)
            p:endDialog()
        end
    elseif p:mapID() == 10110 then
        p:ask(3253, {2864})
    elseif answer == 2864 then
        p:teleport(7858, 312)
        p:endDialog()

    end
end

RegisterNPCDef(npc)
