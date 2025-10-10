local GATHER_SKILL_BASE_DURATION = rawget(_G, "GATHER_SKILL_BASE_DURATION") or 12000
local GATHER_QUANTITY_MULTIPLIER = rawget(_G, "GATHER_QUANTITY_MULTIPLIER") or 1

---@type table<number, fun(p:Player, cellId:number)>
SKILLS = {}

---@class SkillRequirements
---@field jobID number
---@field jobLvl number
---@field toolIDs number[]
---@field toolType number

---@class GatherJobSkillDef
---@field id number
---@field obj InteractiveObjectDef
---@field minLvl number
---@field itemID number
---@field rewardFn fun(p):table{number, ItemStack}
---@field xp number
---@field respawn number[2]

---@param p Player
---@param requirements SkillRequirements
---@return boolean passed
local function checkRequirements(p, requirements)
    if not requirements then return true end

    local jobLvl = 0
    if requirements.jobID then
        jobLvl = p:jobLevel(requirements.jobID)
        -- Doesn't know the job
        -- TODO: Chat message ?
        if jobLvl == 0 then
            print("PLAYER DOESN'T KNOW JOB")
            return false end
    end

    if requirements.jobLvl and jobLvl < requirements.jobLvl then
        print("PLAYER TOO LOW LEVEL AT JOB")
        -- Not high level enough
        -- TODO: Chat message ?
        return false
    end

    local tool = nil
    if requirements.toolIDs or requirements.toolID or requirements.toolType then
        if requirements.jobID then
            tool = p:jobTool(requirements.jobID)
        end

        if not tool then
            tool = p:gearAt(WeaponSlot)
        end

        if not tool then
            print("NO TOOL FOR JOB")
            return false
        end

        local toolIDs = requirements.toolIDs
        if requirements.toolID then
            toolIDs = {requirements.toolID}
        elseif requirements.toolId then
            toolIDs = {requirements.toolId}
        end

        if toolIDs then
            if type(toolIDs) ~= "table" then
                toolIDs = {toolIDs}
            end

            if not table.contains(toolIDs, tool:id()) then
                print("WRONG TOOL FOR JOB")
                return false
            end
        end

        if requirements.toolType and tool:type() ~= requirements.toolType then
            print("WRONG TOOL TYPE FOR JOB")
            return false
        end
    end

    return true
end

---@alias GatherRewardFn fun(p:Player)
---@alias GatherDurationFn fun(p:Player):number

---@param skillId number
---@param requirements SkillRequirements
---@param ingredientCountFn fun(p:Player):number
function registerCraftSkill(skillId,  requirements, ingredientCountFn)
    SKILLS[skillId] = function(p, cellId)
        if not checkRequirements(p, requirements) then return end

        -- Animation
        local map = p:map()

        if map:getAnimationState(cellId) == AnimStates.READY then
            -- Official: sends LOCKED(F=2) then IN_USE (F=3) in the same packet
            -- Official: sends READYING(F=5) after ~55 seconds

            -- map:setAnimationState(cellId, AnimStates.LOCKED)
            map:setAnimationState(cellId, AnimStates.IN_USE)
            World:delayForMs(55000, function()
                map:setAnimationState(cellId, AnimStates.READYING)
            end)
        end

        return p:useCraftSkill(skillId, ingredientCountFn(p))
    end
end

---@param minTime number
---@param maxTime number
---@return fun():number
function respawnBetweenMillis(minTime, maxTime)
    return function()
        return math.random(minTime, maxTime)
    end
end

---@param skillId number
---@param durationFn GatherDurationFn
---@param rewardFn GatherRewardFn
---@param respawnIntervalFn fun():number
---@param requirements SkillRequirements
function registerGatherSkill(skillId, actorAnimID, durationFn, rewardFn, respawnIntervalFn, requirements)
    ---@param p Player
    SKILLS[skillId] = function(p, cellId)
        if not checkRequirements(p, requirements) then return end

        local map = p:map()
        if map:getAnimationState(cellId) ~= AnimStates.READY then
            print("OBJECT NOT READY")
            -- TODO: Chat message ?
            return
        end

        map:setAnimationState(cellId, AnimStates.LOCKED)
        p:setExchangeAction(UsingObjectAction)

        local duration = durationFn(p)

        -- Actor animation
        local actionParams = tostring(cellId)..","..tostring(duration)
        if actorAnimID then
            actionParams = actionParams .. "," .. tostring(actorAnimID)
        end
        p:map():sendAction(p, 0, 501, actionParams)

        World:delayForMs(duration, function()
            -- Done Gathering, reward
            rewardFn(p)

            -- animate object
            map:setAnimationState(cellId, AnimStates.IN_USE)

            p:clearExchangeAction(UsingObjectAction)
            -- Respawn
            if not respawnIntervalFn then return end

            local respawnDelay = respawnIntervalFn()
            World:delayForMs(respawnDelay, function()
                if map:getAnimationState(cellId) ~= AnimStates.NOT_READY then return end

                map:setAnimationState(cellId, AnimStates.READYING)
            end)
        end)
    end
end

---@param p Player
---@param itemID number
---@param quantity number
function gatherSkillAddItem(p, itemID, quantity)
    p:addItem(itemID, quantity)
    p:showReceivedItem(p:id(), quantity)
end

---@param jobID number
---@param toolInfo table<>
---@param skills GatherJobSkillDef[]
function registerGatherJobSkills(jobID, toolInfo, skills)
    for _, sk in pairs(skills) do
        local durationForPlayer = function(p)
            local jobLvl = p:jobLevel(jobID)
            return math.floor(GATHER_SKILL_BASE_DURATION / (1 + jobLvl * 0.01))
        end

        ---@param p Player
        local rewardFn = function(p)
            local lvlDiff = p:jobLevel(jobID) - sk.minLvl
            local quantity = math.random(1, 2 + math.floor(lvlDiff / 5))

            local itemID = sk.itemID
            local xp = sk.xp
            if sk.rewardFn then
                local rXp, rStack = sk:rewardFn(p)
                xp = rXp
                itemID = rStack.itemID
                quantity = rStack.quantity
            end

            quantity = math.max(1, math.floor(quantity * GATHER_QUANTITY_MULTIPLIER))

            gatherSkillAddItem(p, itemID, quantity)
            if xp >0 then p:addJobXP(jobID, xp) end

            p:trySpawnResourceProtector(jobID, sk.itemID)
        end


        local req = {jobID = jobID, jobLvl =  sk.minLvl}
        if toolInfo.toolType then req.toolType = toolInfo.toolType end
        if toolInfo.toolID then req.toolID = toolInfo.toolID end

        registerGatherSkill(
            sk.id,
            nil,
            durationForPlayer,
            rewardFn,
            respawnBetweenMillis(sk.respawn[1], sk.respawn[2]),
            req
        )
    end
end

---@param jobID number
function ingredientsForCraftJob(jobID)
    ---@param p Player
    return function(p)
        local lvl = p:jobLevel(jobID)

        if lvl >= 90 then
            return 9
        elseif lvl >= 70 then
            return 7
        elseif lvl >= 50 then
            return 6
        elseif lvl >= 30 then
            return 5
        elseif lvl >= 10 then
            return 4
        elseif lvl >= 1 then
            return 3
        else
            return 2
        end
    end
end

function successRateForCraftJob(jobID)
    ---@param p Player
    return function(p)
        local lvl = p:jobLevel(jobID)

        if lvl >= 90 then
            return 99
        elseif lvl < 10 then
            return 50
        else
            local step = math.floor((lvl + 10) / 10) - 1
            return 54 + step * 5
        end
    end
end
