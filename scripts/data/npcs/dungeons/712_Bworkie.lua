local npc = Npc(712, 1243)

local function handleBakerJobDialogue(p, answer)
    if answer == 0 then p:ask(1903, {1648, 1647, 1947})
    elseif answer == 1648 then p:ask(1905, {1641})
    elseif answer == 1641 then p:ask(1906)
    elseif answer == 1947 then p:ask(132)
    elseif answer == 1647 then p:ask(1904, {1946})
    elseif answer == 1946 then p:ask(432, {358})
    elseif answer == 358 then
        if p:tryLearnJob(BakerJob) then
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
function npc:onTalk(p, answer)
    if p:mapID() == 7546 and handleBakerJobDialogue(p, answer) then
        return
    end
    BworkerDungeon:onTalkToGateKeeper(p, answer)
end

RegisterNPCDef(npc)
