class dofus.graphics.gapi.ui.Login extends dofus.graphics.gapi.core.DofusAdvancedComponent
{
   static var CLASS_NAME = "Login";
   var _bHideNext = false;
   var _nLastRegisterTime = 0;
   function Login()
   {
      super();
      this._mcGoToStatus._visible = false;
      this._lblGoToStatus._visible = false;
      this._mcNoGiftsBanner._visible = false;
      this._mcMask._visible = false;
      this.fillCommunityID();
   }
   function set language(sLanguage)
   {
      this._sLanguage = sLanguage;
   }
   function set canAutoLogOn(bCanAutoLogOn)
   {
      this._bCanAutoLogOn = bCanAutoLogOn;
   }
   function get tiAccount()
   {
      return this._tiAccount;
   }
   function get tiPassword()
   {
      return this._tiPassword;
   }
   function isLoaded()
   {
      return this._bLoaded;
   }
   function onLoaded()
   {
      this._bLoaded = true;
   }
   function autoLogin(sLogin, sPass)
   {
      if(sLogin != undefined && (sPass != undefined && (sLogin != null && (sPass != null && (sLogin != "null" && (sPass != "null" && (sLogin != "" && sPass != "")))))))
      {
         this._tiAccount.text = sLogin;
         this._tiPassword.text = sPass;
         if(dofus.Constants.USE_JS_LOG && _global.CONFIG.isNewAccount)
         {
            this.getURL("JavaScript:WriteLog(\'AutoLogin;" + sLogin + "/" + sPass + "\')");
         }
         delete _root.htmlLogin;
         delete _root.htmlPassword;
         this.click({target:this._btnOK});
         return undefined;
      }
   }
   function zaapAutoLogin(bForce)
   {
      if(!dofus.ZaapConnect.isEnabled() || dofus.ZaapConnect.getInstance().isDisabledOnError)
      {
         return undefined;
      }
      if(!bForce && getTimer() - this._nLastRegisterTime < 1000)
      {
         return undefined;
      }
      this.disableZaapConnectButton(this.api.lang.getText("LOADER_AUTO_LOGIN"));
      this._nLastRegisterTime = getTimer();
      var _loc3_ = dofus.ZaapConnect.getInstance().consumeAuthToken();
      if(_loc3_ == undefined)
      {
         dofus.ZaapConnect.getInstance().renewAuthKey();
         return undefined;
      }
      var _loc4_ = dofus.aks.Account.ACTION_LOGIN_WITH_ZAAP_TOKEN;
      this.onLogin(_loc4_,_loc3_,true);
   }
   function refreshAutoLoginUi()
   {
      var _loc3_ = dofus.ZaapConnect.isEnabled();
      this._btnOK._visible = !_loc3_;
      this._btnForget._visible = !_loc3_;
      this._tiAccount._visible = !_loc3_;
      this._tiPassword._visible = !_loc3_;
      this._lblAccount._visible = !_loc3_;
      this._lblPassword._visible = !_loc3_;
      this._lblForget._visible = !_loc3_;
      this._lblSubscribe._visible = !_loc3_;
      this._mcSubscribe._visible = !_loc3_;
      this._mcPasswordIdentification._visible = !_loc3_;
      this._lblAutoconnect._visible = _loc3_;
      this._mcAutoconnect._visible = _loc3_;
      this._mcCaution._visible = !_global.CONFIG.isStreaming && !_loc3_;
      if(this._mcAutoconnect._visible && _loc3_)
      {
         var _loc4_ = dofus.ZaapConnect.getInstance();
         if(_loc4_ != undefined && _loc4_.isDisabledOnError)
         {
            if(_loc4_.disabledOnErrorLangKey != undefined)
            {
               this.api.kernel.showMessage(undefined,this.api.lang.getText(_loc4_.disabledOnErrorLangKey),"ERROR_BOX");
            }
            this.disableZaapConnectButton(this.api.lang.getText("ERROR_WORD"));
         }
      }
   }
   function disableZaapConnectButton(sText)
   {
      this._mcAutoconnect.enabled = false;
      this._mcMask._visible = true;
      this._lblAutoconnect.text = sText;
   }
   function reenableZaapConnectButton()
   {
      if(!dofus.ZaapConnect.isEnabled() || dofus.ZaapConnect.getInstance().isDisabledOnError)
      {
         return undefined;
      }
      if(this._mcAutoconnect.enabled)
      {
         return undefined;
      }
      this._mcAutoconnect.enabled = true;
      this._mcMask._visible = false;
      this._lblAutoconnect.text = this.api.lang.getText("BEGIN_LOGIN");
   }
   function init()
   {
      super.init(false,dofus.graphics.gapi.ui.Login.CLASS_NAME);
   }
   function createChildren()
   {
      this.api.datacenter.Basics.inGame = false;
      this._cbPorts._visible = false;
      this._lblRememberMe._visible = false;
      this._btnRememberMe._visible = false;
      this._mcAdvancedBackground._visible = false;
      this._btnTestServer._visible = dofus.Constants.TEST;
      if(!dofus.Constants.TEST && !dofus.Constants.ALPHA)
      {
         this._lblTestServer._visible = false;
         this._lblTestServerInfo._visible = false;
         this._mcBackgroundHidder._visible = false;
      }
      this._mcBanner.gotoAndStop(random(5) + 1);
      this.addToQueue({object:this,method:this.addListeners});
      this.addToQueue({object:this,method:this.initTexts});
      this.addToQueue({object:this,method:this.initInput});
      this.addToQueue({object:this,method:this.loadFlags});
      this.addToQueue({object:this,method:this.initLanguages});
      this.addToQueue({object:this,method:this.constructPortsList});
      this.addToQueue({object:this,method:this.initSavedAccount});
      this.hideServerStatus();
      this._siServerStatus = new dofus.datacenter.ServerInformations();
      this._siServerStatus.addEventListener("onData",this);
      this._siServerStatus.addEventListener("onLoadError",this);
      this._siServerStatus.load();
      this.showLastAlertButton(false);
      if(this.api.lang.getConfigText("ENABLE_ALERTY_LINK"))
      {
         var _loc4_ = this.api.lang.getConfigText("ALERTY_LINK");
         if(_loc4_ != "")
         {
            this._xAlert = new XML();
            this._xAlert.ignoreWhite = true;
            var _owner = this;
            this._xAlert.onLoad = function(bSuccess)
            {
               _owner.onAlertLoad(bSuccess);
            };
            this._xAlert.load(_loc4_);
         }
      }
      this._mcServersStateHighlight._visible = false;
      this._mcServersStateHighlight.gotoAndStop(1);
      this._mcEvolutionsHighlight._visible = false;
      this._mcEvolutionsHighlight.gotoAndStop(1);
      this.addToQueue({object:this,method:this.autoLogin,params:[_root.htmlLogin,_root.htmlPassword]});
      this.addToQueue({object:this,method:this.onLoaded,params:[]});
      if(this._xAlert == undefined)
      {
         this.addToQueue({object:this,method:this.onAlertLoad,params:[false]});
      }
      if(dofus.Constants.USE_JS_LOG && _global.CONFIG.isNewAccount)
      {
         this.getURL("JavaScript:WriteLog(\'LoginScreen\')");
      }
   }
   function initSavedAccount()
   {
      this._btnRememberMe.selected = this.api.kernel.OptionsManager.getOption("RememberAccountName");
      if(!dofus.Constants.DEBUG && this.api.kernel.OptionsManager.getOption("RememberAccountName"))
      {
         this._tiAccount.text = this.api.kernel.OptionsManager.getOption("LastAccountNameUsed");
         this._tiPassword.setFocus();
      }
   }
   function initPayingCommunity()
   {
      var _loc2_ = this.api.lang.getConfigText("FREE_COMMUNITIES");
      var _loc3_ = 0;
      while(_loc3_ < _loc2_.length)
      {
         if(_loc2_[_loc3_] == this.api.datacenter.Basics.aks_community_id)
         {
            this._btnMembers._visible = false;
            this._mcMembersBackground._visible = false;
            this.api.datacenter.Basics.aks_is_free_community = true;
            return undefined;
         }
         _loc3_ += 1;
      }
      this.api.datacenter.Basics.aks_is_free_community = dofus.Constants.BETAVERSION <= 0 ? false : true;
   }
   function loadNews()
   {
      if(this.api.lang.getConfigText("ENABLE_RSS_NEWS"))
      {
         var _loc2_ = new ank.utils.rss.RSSLoader();
         _loc2_.addEventListener("onRSSLoadError",this);
         _loc2_.addEventListener("onBadRSSFile",this);
         _loc2_.addEventListener("onRSSLoaded",this);
         var _loc3_ = this.api.lang.getConfigText("RSS_LINK");
         if(_loc3_ != "")
         {
            _loc2_.load(_loc3_);
         }
      }
   }
   function loadGifts()
   {
      if(!this.api.lang.getConfigText("ENABLE_GIFTS_LINK"))
      {
         this.onGifts(undefined,false);
         return undefined;
      }
      var _loc2_ = new LoadVars();
      _loc2_.owner = this;
      _loc2_.onLoad = function(bSuccess)
      {
         this.owner.onGifts(this,bSuccess);
      };
      if(dofus.Constants.TRIPLEFRAMERATE)
      {
         _loc2_.load(this.api.lang.getConfigText("GIFTS_LINK_TRIPLEFRAMERATE"));
      }
      else
      {
         _loc2_.load(this.api.lang.getConfigText("GIFTS_LINK"));
      }
   }
   function loadFlags()
   {
      var ref = this;
      var _loc3_ = _global.CONFIG.languages;
      var _loc4_ = 0;
      _loc5_;
      _loc6_;
      _loc7_;
      while(_loc4_ < _loc3_.length)
      {
         var _loc8_ = _loc3_[_loc4_];
         var _loc9_ = this.attachMovie("UI_LoginLanguage" + _loc8_.toUpperCase(),"_mcFlag" + _loc8_.toUpperCase(),this.getNextHighestDepth());
         if(_loc5_ == undefined)
         {
            var _loc10_ = (this._mcBgFlags._width - _loc3_.length * _loc9_._width) / (_loc3_.length + 1);
            var _loc5_ = this._mcBgFlags._x + _loc10_;
            var _loc6_ = this._mcBgFlags._y + (this._mcBgFlags._height - _loc9_._height) / 2;
         }
         _loc9_._x = _loc5_;
         _loc9_._y = _loc6_;
         _loc9_._visible = false;
         _loc9_.onRelease = function()
         {
            ref.click({target:this,ref:ref});
         };
         _loc9_.onRollOver = function()
         {
            ref.over({target:this,ref:ref});
         };
         _loc9_.onRollOut = function()
         {
            ref.out({target:this,ref:ref});
         };
         var _loc11_ = this.attachMovie("UI_Login_flagsMask","_mcMask" + _loc8_.toUpperCase(),this.getNextHighestDepth());
         _loc11_._x = _loc5_;
         _loc11_._y = _loc6_;
         _loc11_._visible = true;
         _loc5_ += _loc10_ + _loc9_._width;
         _loc4_ += 1;
      }
   }
   function addListeners()
   {
      this._btnShowLastAlert.addEventListener("click",this);
      var ref = this;
      this._btnDownload.addEventListener("click",this);
      this._btnOK.addEventListener("click",this);
      this._btnCopyrights.addEventListener("click",this);
      this._btnDetails.addEventListener("click",this);
      this._btnMembers.addEventListener("click",this);
      this._btnEvolutions.addEventListener("click",this);
      this._btnServersState.addEventListener("click",this);
      this._btnTestServer.addEventListener("click",this);
      this._btnForget.addEventListener("click",this);
      this._btnBackToNews.addEventListener("click",this);
      this._btnRememberMe.addEventListener("click",this);
      this._mcGoToStatus.onPress = function()
      {
         ref.click({target:this});
      };
      this._mcSubscribe.onPress = function()
      {
         ref.click({target:this});
      };
      this._mcAutoconnect.onPress = function()
      {
         ref.click({target:this});
      };
      this._cbPorts.addEventListener("itemSelected",this);
      this._lstNews.addEventListener("itemSelected",this);
      this.api.kernel.KeyManager.addShortcutsListener("onShortcut",this);
      this.disableMyFlag();
   }
   function initTexts()
   {
      this._lblAccount.text = this.api.lang.getText("LOGIN_ACCOUNT");
      this._lblPassword.text = this.api.lang.getText("LOGIN_PASSWORD");
      var _loc3_ = dofus.Constants.VERSION + "." + dofus.Constants.SUBVERSION + "." + dofus.Constants.SUBSUBVERSION + (dofus.Constants.BETAVERSION <= 0 ? "" : " BETA " + dofus.Constants.BETAVERSION);
      var _loc4_ = String(this.api.lang.getLangVersion());
      this._lblCopyright.text = this.api.lang.getText("COPYRIGHT",[new Date().getUTCFullYear()]) + " (" + _loc3_ + " - " + _loc4_ + ")";
      this._lblForget.text = this.api.lang.getText("LOGIN_FORGET");
      this._lblDetails.text = this.api.lang.getText("ADVANCED_LOGIN") + " >>";
      this._lblAutoconnect.text = this.api.lang.getText("BEGIN_LOGIN");
      this._lblSubscribe.text = this.api.lang.getText("LOGIN_SUBSCRIBE");
      this.refreshAutoLoginUi();
      this._btnDownload.label = this.api.lang.getText("LOGIN_DOWNLOAD");
      this._btnMembers.label = this.api.lang.getText("LOGIN_MEMBERS");
      this._btnEvolutions.label = this.api.lang.getText("EVOLUTIONS");
      this._btnServersState.label = this.api.lang.getText("SERVERS_STATES");
      this._btnTestServer.label = dofus.Constants.TEST != true ? this.api.lang.getText("TEST_SERVER_ACCESS") : this.api.lang.getText("NORMAL_SERVER_ACCESS");
      if(dofus.Constants.ALPHA)
      {
         this._lblTestServer.text = this.api.lang.getText("ALPHA_BUILD_ALERT");
         this._lblTestServerInfo.text = this.api.lang.getText("ALPHA_BUILD_INFO");
         this._lblTestServerInfo.styleName = "GreenNormalCenterBoldLabel";
      }
      else
      {
         this._lblTestServer.text = this.api.lang.getText("TEST_SERVER_ALERT");
         this._lblTestServerInfo.text = this.api.lang.getText("TEST_SERVER_INFO");
         this._lblTestServerInfo.styleName = "WhiteNormalCenterBoldLabel";
      }
      this._lblServerStatusTitle.text = this.api.lang.getText("SERVERS_STATES");
      this._btnBackToNews.label = this.api.lang.getText("BACK_TO_NEWS");
      this._lblGoToStatus.text = this.api.lang.getText("GO_TO_STATUS");
      this._lblRememberMe.text = this.api.lang.getText("REMEMBER_ME");
      if(_global.CONFIG.isStreaming)
      {
         this._lblAccount.text = this.api.lang.getText("STREAMING_LOGIN_ACCOUNT");
         this._lblRememberMe.text = this.api.lang.getText("STREAMING_REMEMBER_ME");
      }
      var ref = this;
      this._mcNoGiftsBanner._mcPurple.onRollOver = function()
      {
         ref.over({target:this});
      };
      this._mcNoGiftsBanner._mcPurple.onRollOut = function()
      {
         ref.out({target:this});
      };
      this._mcNoGiftsBanner._mcEmerald.onRollOver = function()
      {
         ref.over({target:this});
      };
      this._mcNoGiftsBanner._mcEmerald.onRollOut = function()
      {
         ref.out({target:this});
      };
      this._mcNoGiftsBanner._mcTurquoise.onRollOver = function()
      {
         ref.over({target:this});
      };
      this._mcNoGiftsBanner._mcTurquoise.onRollOut = function()
      {
         ref.out({target:this});
      };
      this._mcNoGiftsBanner._mcEbony.onRollOver = function()
      {
         ref.over({target:this});
      };
      this._mcNoGiftsBanner._mcEbony.onRollOut = function()
      {
         ref.out({target:this});
      };
      this._mcNoGiftsBanner._mcIvory.onRollOver = function()
      {
         ref.over({target:this});
      };
      this._mcNoGiftsBanner._mcIvory.onRollOut = function()
      {
         ref.out({target:this});
      };
      this._mcNoGiftsBanner._mcOchre.onRollOver = function()
      {
         ref.over({target:this});
      };
      this._mcNoGiftsBanner._mcOchre.onRollOut = function()
      {
         ref.out({target:this});
      };
      if(this.api.config.isStreaming)
      {
         this._lblDetails._visible = false;
         this._btnDetails._visible = false;
         this._btnRememberMe._x = this._phRememberMe._x + this._btnRememberMe._x - this._lblRememberMe._x;
         this._btnRememberMe._y = this._phRememberMe._y + this._btnRememberMe._y - this._lblRememberMe._y;
         this._lblRememberMe._x = this._phRememberMe._x;
         this._lblRememberMe._y = this._phRememberMe._y;
         this._lblRememberMe._visible = true;
         this._btnRememberMe._visible = true;
      }
   }
   function initInput()
   {
      var ref = this;
      this._mcPasswordIdentification._mcInfoAccount.onRollOver = function()
      {
         ref.over({target:this,ref:ref});
      };
      this._mcPasswordIdentification._mcInfoAccount.onRollOut = function()
      {
         ref.out({target:this,ref:ref});
      };
      this._tiAccount.tabIndex = 1;
      this._tiPassword.tabIndex = 2;
      this._btnOK.tabIndex = 3;
      this._tiPassword.password = true;
      var _loc2_ = false;
      if(dofus.Constants.DEBUG)
      {
         this._tiAccount.restrict = "\\-a-zA-Z0-9|@+._[]";
         this._tiAccount.maxChars = 50;
         var _loc3_ = SharedObject.getLocal(dofus.Constants.OPTIONS_SHAREDOBJECT_NAME).data.loginInfos;
         if(_loc3_ != undefined)
         {
            this._tiAccount.text = _loc3_.account;
            this._tiPassword.text = _loc3_.password;
            _loc2_ = true;
         }
      }
      else
      {
         this._tiAccount.restrict = "\\-a-zA-Z0-9@+._";
         this._tiAccount.maxChars = 50;
      }
      if(!_loc2_)
      {
         this._tiAccount.setFocus();
      }
   }
   function initLanguages()
   {
      var _loc3_ = new ank.utils.ExtendedArray();
      var _loc4_ = _global.CONFIG.languages;
      var _loc5_ = 0;
      while(_loc5_ < _loc4_.length)
      {
         this["_mcFlag" + String(_loc4_[_loc5_]).toUpperCase()]._visible = true;
         _loc5_ += 1;
      }
   }
   function showAlert(xNode)
   {
      var _loc3_ = "";
      while(xNode != undefined)
      {
         _loc3_ += xNode.toString();
         xNode = xNode.nextSibling;
      }
      var _loc4_ = this.gapi.loadUIComponent("AskAlertServer","AskAlertServer",{title:this.api.lang.getText("SERVER_ALERT"),text:_loc3_,hideNext:this._bHideNext});
      _loc4_.addEventListener("close",this);
   }
   function fillCommunityID()
   {
      var _loc4_ = _global[dofus.Constants.GLOBAL_SO_OPTIONS_NAME].data.communityID;
      var _loc5_ = _global[dofus.Constants.GLOBAL_SO_OPTIONS_NAME].data.detectedCountry;
      if(_root.htmlLang != undefined)
      {
         _loc4_ = this.getCommunityFromCountry(_root.htmlLang);
         _loc5_ = _root.htmlLang;
      }
      if(_loc4_ != undefined && (!_global.isNaN(_loc4_) && _loc4_ > -1))
      {
         this.api.datacenter.Basics.aks_community_id = _loc4_;
         this.api.datacenter.Basics.aks_detected_country = _loc5_;
         this.updateFromCommunity();
      }
      else
      {
         var _loc6_ = this.api.lang.getConfigText("DEFAULT_COMMUNITY");
         var _loc7_ = _loc6_.split(",");
         if(_loc7_ == undefined || (_loc7_[0] == undefined || (_loc7_[1] == undefined || (_loc7_[0] == "??" || (_loc7_[1] == "?" || _global.isNaN(_loc7_[1]))))))
         {
            this.api.datacenter.Basics.aks_detected_country = this.api.config.language.toUpperCase();
            this.api.datacenter.Basics.aks_community_id = this.getCommunityFromCountry(this.api.datacenter.Basics.aks_detected_country);
         }
         else
         {
            this.api.datacenter.Basics.aks_community_id = Number(_loc7_[1]);
            this.api.datacenter.Basics.aks_detected_country = _loc7_[0];
         }
         this.updateFromCommunity();
      }
   }
   function updateFromCommunity()
   {
      this.addToQueue({object:this,method:this.loadNews});
      this.addToQueue({object:this,method:this.loadGifts});
      this.saveCommunityAndCountry();
      this.initPayingCommunity();
      if(_global.CONFIG.isStreaming)
      {
         this._btnMembers._visible = false;
         this._mcMembersBackground._visible = false;
         this.api.datacenter.Basics.aks_is_free_community = true;
      }
      this.disableMyFlag();
   }
   function disableMyFlag()
   {
      if(this.api.datacenter.Basics.aks_community_id == undefined || _global.isNaN(this.api.datacenter.Basics.aks_community_id))
      {
         return undefined;
      }
      switch(this.api.datacenter.Basics.aks_community_id)
      {
         case 0:
            this._mcFlagFR.onRelease = undefined;
            this._mcFlagFR.onRollOver = undefined;
            this._mcFlagFR.onRollOut = undefined;
            break;
         case 1:
            this._mcFlagUK.onRelease = undefined;
            this._mcFlagUK.onRollOver = undefined;
            this._mcFlagUK.onRollOut = undefined;
            break;
         case 2:
            this._mcFlagEN.onRelease = undefined;
            this._mcFlagEN.onRollOver = undefined;
            this._mcFlagEN.onRollOut = undefined;
            break;
         case 3:
            this._mcFlagDE.onRelease = undefined;
            this._mcFlagDE.onRollOver = undefined;
            this._mcFlagDE.onRollOut = undefined;
            break;
         case 4:
            this._mcFlagES.onRelease = undefined;
            this._mcFlagES.onRollOver = undefined;
            this._mcFlagES.onRollOut = undefined;
            break;
         case 5:
            this._mcFlagRU.onRelease = undefined;
            this._mcFlagRU.onRollOver = undefined;
            this._mcFlagRU.onRollOut = undefined;
            break;
         case 6:
            this._mcFlagPT.onRelease = undefined;
            this._mcFlagPT.onRollOver = undefined;
            this._mcFlagPT.onRollOut = undefined;
            break;
         case 7:
            this._mcFlagNL.onRelease = undefined;
            this._mcFlagNL.onRollOver = undefined;
            this._mcFlagNL.onRollOut = undefined;
            break;
         case 9:
            this._mcFlagIT.onRelease = undefined;
            this._mcFlagIT.onRollOver = undefined;
            this._mcFlagIT.onRollOut = undefined;
      }
   }
   function saveCommunityAndCountry()
   {
      _global[dofus.Constants.GLOBAL_SO_OPTIONS_NAME].data.communityID = this.api.datacenter.Basics.aks_community_id;
      _global[dofus.Constants.GLOBAL_SO_OPTIONS_NAME].data.detectedCountry = this.api.datacenter.Basics.aks_detected_country;
   }
   function showServerStatus()
   {
      this._mcBgServerStatus._visible = true;
      this._mcServerStateBackground._visible = true;
      this._lblServerStatusTitle._visible = true;
      this._taServerStatus._visible = true;
      this._btnBackToNews._visible = true;
      this._lstNews._visible = false;
      this._mcGoToStatus._visible = false;
      this._lblGoToStatus._visible = false;
   }
   function hideServerStatus()
   {
      this._mcBgServerStatus._visible = false;
      this._mcServerStateBackground._visible = false;
      this._lblServerStatusTitle._visible = false;
      this._taServerStatus._visible = false;
      this._btnBackToNews._visible = false;
      this._lstNews._visible = true;
      if(this._bGoToStatusIsShown)
      {
         this.showGoToStatus();
      }
   }
   function showGoToStatus()
   {
      if(!this.api.lang.getConfigText("ENABLE_SERVER_STATUS"))
      {
         return undefined;
      }
      this._bGoToStatusIsShown = true;
      this._mcGoToStatus._visible = true;
      this._lblGoToStatus._visible = true;
   }
   function hideGoToStatus()
   {
      this._bGoToStatusIsShown = false;
      this._mcGoToStatus._visible = false;
      this._lblGoToStatus._visible = false;
   }
   function showLastAlertButton(bShow)
   {
      if(dofus.ZaapConnect.isEnabled() && bShow)
      {
         return undefined;
      }
      this._btnShowLastAlert._visible = bShow;
      this._mcCaution._visible = bShow;
   }
   function switchLanguage(sLanguage)
   {
      this.api.config.language = sLanguage;
      this.api.electron.setLanguage(sLanguage);
      this.api.kernel.clearCache();
   }
   function constructPortsList()
   {
      var _loc2_ = this.api.lang.getConfigText("SERVER_PORT");
      var _loc3_ = new ank.utils.ExtendedArray();
      var _loc4_ = 0;
      while(_loc4_ < _loc2_.length)
      {
         if(!this.api.config.isStreaming || Number(_loc2_[_loc4_]) > 1024)
         {
            _loc3_.push({label:this.api.lang.getText("SERVER_PORT") + " : " + _loc2_[_loc4_],data:_loc2_[_loc4_]});
         }
         _loc4_ += 1;
      }
      this._cbPorts.dataProvider = _loc3_;
      if(!this.api.config.isStreaming || Number(_loc2_[this.api.kernel.OptionsManager.getOption("ServerPortIndex")]) > 1024)
      {
         this._cbPorts.selectedIndex = this.api.kernel.OptionsManager.getOption("ServerPortIndex");
         this._nServerPort = _loc2_[this.api.kernel.OptionsManager.getOption("ServerPortIndex")];
      }
      else
      {
         var _loc5_ = -1;
         var _loc6_ = 0;
         while(_loc6_ < _loc2_.length)
         {
            if(Number(_loc2_[_loc6_]) > 1024)
            {
               _loc5_ = _loc6_;
            }
            _loc6_ += 1;
         }
         if(_loc5_ < 0)
         {
            this.api.kernel.showMessage(undefined,this.api.lang.getText("ERROR_NO_PORT_AVAILABLE_BEYOND_1024"),"ERROR_BOX");
            return undefined;
         }
         this._cbPorts.selectedIndex = _loc5_;
         this._nServerPort = _loc2_[_loc5_];
         this.api.kernel.OptionsManager.setOption("ServerPortIndex",_loc5_);
      }
   }
   function getCommunityFromCountry(sCountry)
   {
      var _loc3_ = this.api.lang.getServerCommunities();
      var _loc4_ = 0;
      while(_loc4_ < _loc3_.length)
      {
         var _loc5_ = _loc3_[_loc4_].c;
         var _loc6_ = 0;
         while(_loc6_ < _loc5_.length)
         {
            if(_loc5_[_loc6_] == sCountry)
            {
               return _loc3_[_loc4_].i;
            }
            _loc6_ += 1;
         }
         _loc4_ += 1;
      }
      return -1;
   }
   function onShortcut(sShortcut)
   {
      var _loc3_ = this.api.ui.getUIComponent("ChooseNickName");
      var _loc4_ = this.api.ui.getUIComponent("AskOkOnLogin");
      if(sShortcut == "ACCEPT_CURRENT_DIALOG" && (Selection.getFocus() != undefined && (_loc3_ == undefined && _loc4_ == undefined || _loc3_ == null && _loc4_ == null)))
      {
         this.onLogin(this._tiAccount.text,this._tiPassword.text);
         return false;
      }
      return true;
   }
   function onAlertLoad(bSuccess)
   {
      var _loc3_ = false;
      if(bSuccess)
      {
         this._sAlertID = this._xAlert.firstChild.attributes.id;
         var _loc4_ = String(this._xAlert.firstChild.attributes.ignoreVersion).split("|");
         this._bHideNext = SharedObject.getLocal(dofus.Constants.OPTIONS_SHAREDOBJECT_NAME).data.lastAlertID == this._sAlertID;
         if(!this._bHideNext)
         {
            var _loc5_ = dofus.Constants.VERSION + "." + dofus.Constants.SUBVERSION + "." + dofus.Constants.SUBSUBVERSION;
            var _loc6_ = true;
            var _loc7_ = 0;
            while(_loc7_ < _loc4_.length)
            {
               if(_loc4_[_loc7_] == _loc5_ || _loc4_[_loc7_] == "*")
               {
                  _loc6_ = false;
               }
               _loc7_ += 1;
            }
            _loc3_ = _loc6_;
            if(_loc6_)
            {
               this.addToQueue({object:this,method:this.showAlert,params:[this._xAlert.firstChild.firstChild]});
            }
         }
         this.showLastAlertButton(true);
      }
      if(!_loc3_ && this._bCanAutoLogOn)
      {
         this.zaapAutoLogin(false);
      }
   }
   function itemSelected(oEvent)
   {
      switch(oEvent.target._name)
      {
         case "_cbPorts":
            var _loc3_ = this._cbPorts.selectedItem;
            this._nServerPort = _loc3_.data;
            this.api.kernel.OptionsManager.setOption("ServerPortIndex",this._cbPorts.selectedIndex);
            break;
         case "_lstNews":
            var _loc4_ = ank.utils.rss.RSSItem(oEvent.row.item);
            this.getURL(_loc4_.getLink(),"_blank");
      }
   }
   function onLogin(sLogin, sPassword, bZaapConnect)
   {
      if(this.api.electron.enabled && !this.api.electron.hasSystemInformations())
      {
         this.api.ui.loadUIComponent("WaitingMessage","WaitingMessage",{text:this.api.lang.getText("LOADING_PLEASE_WAIT")},{bAlwaysOnTop:true,bStayIfPresent:true});
         _global.setTimeout(this,"onLogin",200,sLogin,sPassword,bZaapConnect);
         return undefined;
      }
      if(!dofus.Constants.DEBUG && this._tiPassword.text != undefined)
      {
         this._tiPassword.text = "";
      }
      if(sLogin == undefined)
      {
         return undefined;
      }
      if(sPassword == undefined)
      {
         return undefined;
      }
      if(sLogin.length == 0)
      {
         return undefined;
      }
      if(sPassword.length == 0)
      {
         return undefined;
      }
      if(!bZaapConnect)
      {
         if(dofus.Constants.DEBUG)
         {
            var _loc6_ = SharedObject.getLocal(dofus.Constants.OPTIONS_SHAREDOBJECT_NAME);
            _loc6_.data.loginInfos = {account:sLogin,password:sPassword};
            _loc6_.close();
         }
         else if(this.api.kernel.OptionsManager.getOption("RememberAccountName"))
         {
            this.api.kernel.OptionsManager.setOption("LastAccountNameUsed",sLogin);
         }
      }
      this.api.datacenter.Player.login = sLogin;
      if(bZaapConnect)
      {
         this.api.datacenter.Player.zaapToken = sPassword;
         this.api.datacenter.Player.password = undefined;
      }
      else
      {
         this.api.datacenter.Player.password = sPassword;
         this.api.datacenter.Player.zaapToken = undefined;
      }
      if(this._nServerPort == undefined)
      {
         this._nServerPort = this.api.lang.getConfigText("SERVER_PORT")[0];
      }
      if(_global.CONFIG.connexionServer != undefined)
      {
         this._nServerPort = _global.CONFIG.connexionServer.port;
         this._sServerIP = _global.CONFIG.connexionServer.ip;
      }
      if(this._sServerIP == undefined)
      {
         var _loc7_ = this.api.lang.getConfigText("SERVER_NAME");
         var _loc8_ = new ank.utils.ExtendedArray();
         var _loc9_ = Math.floor(Math.random() * _loc7_.length);
         var _loc10_ = 0;
         while(_loc10_ < _loc7_.length)
         {
            _loc8_.push(_loc7_[(_loc9_ + _loc10_) % _loc7_.length]);
            _loc10_ += 1;
         }
         this.api.datacenter.Basics.aks_connection_server = _loc8_;
         this._sServerIP = String(_loc8_.shift());
      }
      this.api.datacenter.Basics.aks_connection_server_port = this._nServerPort;
      _global[dofus.Constants.GLOBAL_SO_OPTIONS_NAME].data.lastServerName = this._sServerName;
      if(dofus.Constants.DEBUG)
      {
         this._lblConnect.text = this._sServerIP + " : " + this._nServerPort;
      }
      if(this._sServerIP == undefined || this._nServerPort == undefined)
      {
         var _loc11_ = this.api.lang.getText("NO_SERVER_ADDRESS");
         this.api.kernel.showMessage(this.api.lang.getText("CONNECTION"),_loc11_ != undefined ? _loc11_ : "Erreur interne\nContacte l\'équipe Dofus","ERROR_BOX",{name:"OnLogin"});
      }
      else
      {
         this.api.network.connect("127.0.0.1",450);
         this.api.ui.loadUIComponent("WaitingMessage","WaitingMessage",{text:this.api.lang.getText("CONNECTING")},{bAlwaysOnTop:true,bForceLoad:true});
      }
   }
   function close(oEvent)
   {
      this._bHideNext = oEvent.hideNext;
      var _loc3_ = SharedObject.getLocal(dofus.Constants.OPTIONS_SHAREDOBJECT_NAME);
      _loc3_.data.lastAlertID = !oEvent.hideNext ? undefined : this._sAlertID;
      _loc3_.flush();
      this._tiAccount.tabEnabled = true;
      this._tiPassword.tabEnabled = true;
      this._btnOK.tabEnabled = true;
   }
   function click(oEvent)
   {
      switch(oEvent.target._name)
      {
         case "_btnShowLastAlert":
            this.showAlert(this._xAlert.firstChild.firstChild);
            break;
         case "_btnDownload":
            this.getURL(this.api.lang.getConfigText("DOWNLOAD_LINK"),"_blank");
            break;
         case "_btnCopyrights":
            this.getURL(this.api.lang.getConfigText("ANKAMA_LINK"),"_blank");
            break;
         case "_btnOK":
            this.onLogin(this._tiAccount.text,this._tiPassword.text,false);
            break;
         case "_mcAutoconnect":
            this.zaapAutoLogin(false);
            break;
         case "_mcSubscribe":
            if(getTimer() - this._nLastRegisterTime < 1000)
            {
               return undefined;
            }
            this._nLastRegisterTime = getTimer();
            if(this.api.lang.getConfigText("REGISTER_INGAME"))
            {
               this._tiAccount.tabEnabled = false;
               this._tiPassword.tabEnabled = false;
               this._btnOK.tabEnabled = false;
               var _loc4_ = this.gapi.loadUIComponent("Register","Register");
               var _loc5_ = dofus.graphics.gapi.ui.Register(_loc4_);
               _loc5_.addEventListener("close",this);
            }
            else if(this.api.config.isStreaming)
            {
               this.getURL("javascript:openLink(\'" + this.api.lang.getConfigText("REGISTER_POPUP_LINK") + "\')");
            }
            else
            {
               this.getURL(this.api.lang.getConfigText("REGISTER_POPUP_LINK"),"_blank");
            }
            break;
         case "_btnForget":
            if(!this.api.config.isStreaming)
            {
               this.getURL(this.api.lang.getConfigText("FORGET_LINK"),"_blank");
            }
            else
            {
               this.getURL("javascript:OpenPopUpRecoverPassword()");
            }
            break;
         case "_btnMembers":
            this.getURL(this.api.lang.getConfigText("MEMBERS_LINK"),"_blank");
            break;
         case "_btnDetails":
            if(this._btnDetails.selected)
            {
               this._aOldFlagsState = [this._mcFlagFR._visible,this._mcFlagEN._visible,this._mcFlagUK._visible,this._mcFlagDE._visible,this._mcFlagES._visible,this._mcFlagRU._visible,this._mcFlagPT._visible,this._mcFlagNL._visible,false,this._mcFlagIT._visible];
               this._mcFlagFR._visible = false;
               this._mcFlagEN._visible = false;
               this._mcFlagUK._visible = false;
               this._mcFlagDE._visible = false;
               this._mcFlagES._visible = false;
               this._mcFlagRU._visible = false;
               this._mcFlagPT._visible = false;
               this._mcFlagNL._visible = false;
               this._mcFlagIT._visible = false;
               this._mcMaskFR._visible = false;
               this._mcMaskEN._visible = false;
               this._mcMaskUK._visible = false;
               this._mcMaskDE._visible = false;
               this._mcMaskES._visible = false;
               this._mcMaskRU._visible = false;
               this._mcMaskPT._visible = false;
               this._mcMaskNL._visible = false;
               this._mcMaskIT._visible = false;
            }
            else
            {
               this._mcFlagFR._visible = this._aOldFlagsState[0] === true;
               this._mcFlagEN._visible = this._aOldFlagsState[1] === true;
               this._mcFlagUK._visible = this._aOldFlagsState[2] === true;
               this._mcFlagDE._visible = this._aOldFlagsState[3] === true;
               this._mcFlagES._visible = this._aOldFlagsState[4] === true;
               this._mcFlagRU._visible = this._aOldFlagsState[5] === true;
               this._mcFlagPT._visible = this._aOldFlagsState[6] === true;
               this._mcFlagNL._visible = this._aOldFlagsState[7] === true;
               this._mcFlagIT._visible = this._aOldFlagsState[9] === true;
               this._mcMaskFR._visible = this.api.datacenter.Basics.aks_community_id != 0;
               this._mcMaskEN._visible = this.api.datacenter.Basics.aks_community_id != 2;
               this._mcMaskUK._visible = this.api.datacenter.Basics.aks_community_id != 1;
               this._mcMaskDE._visible = this.api.datacenter.Basics.aks_community_id != 3;
               this._mcMaskES._visible = this.api.datacenter.Basics.aks_community_id != 4;
               this._mcMaskRU._visible = this.api.datacenter.Basics.aks_community_id != 5;
               this._mcMaskPT._visible = this.api.datacenter.Basics.aks_community_id != 6;
               this._mcMaskNL._visible = this.api.datacenter.Basics.aks_community_id != 7;
               this._mcMaskIT._visible = this.api.datacenter.Basics.aks_community_id != 9;
            }
            this._mcAdvancedBack._y += !this._btnDetails.selected ? -30 : 30;
            this._lblRememberMe._visible = this._btnDetails.selected;
            this._btnRememberMe._visible = this._btnDetails.selected;
            this._mcAdvancedBackground._visible = this._btnDetails.selected;
            this._cbPorts._visible = this._btnDetails.selected;
            this._btnTestServer._visible = !dofus.Constants.TEST ? this._btnDetails.selected && (this.api.lang.getConfigText("TEST_SERVER_ACCESS") && !this.api.config.isStreaming) : true;
            this._lblDetails.text = !this._btnDetails.selected ? this.api.lang.getText("ADVANCED_LOGIN") + " >>" : "<< " + this.api.lang.getText("ADVANCED_LOGIN");
            break;
         case "_btnEvolutions":
            var _loc6_ = SharedObject.getLocal(dofus.Constants.OPTIONS_SHAREDOBJECT_NAME);
            _loc6_.data.forumEvolutions = this._nForumEvolutionsPostCount;
            _loc6_.flush();
            this._mcEvolutionsHighlight._visible = false;
            this._mcEvolutionsHighlight.gotoAndStop(1);
            this.getURL(this.api.lang.getConfigText("FORUM_EVOLUTIONS_LAST_POST"),"_blank");
            break;
         case "_btnServersState":
            var _loc7_ = SharedObject.getLocal(dofus.Constants.OPTIONS_SHAREDOBJECT_NAME);
            _loc7_.data.forumServersState = this._nForumServersStatePostCount;
            _loc7_.flush();
            this._mcServersStateHighlight._visible = false;
            this._mcServersStateHighlight.gotoAndStop(1);
            this.getURL(this.api.lang.getConfigText("FORUM_SERVERS_STATE_LAST_POST"),"_blank");
            break;
         case "_btnTestServer":
            dofus.Constants.TEST = !dofus.Constants.TEST;
            this._visible = false;
            _root._loader.reboot();
            break;
         case "_btnBackToNews":
            this.hideServerStatus();
            break;
         case "_mcGoToStatus":
            this.showServerStatus();
            break;
         case "_btnRememberMe":
            this.api.kernel.OptionsManager.setOption("RememberAccountName",oEvent.target.selected);
            break;
         default:
            if(String(oEvent.target._name).substring(0,7) == "_mcFlag")
            {
               var _loc8_ = String(oEvent.target._name).substr(7,2).toLowerCase();
               if(this.api.config.isStreaming)
               {
                  getURL("FSCommand:" add "language",_loc8_);
               }
               else if((_loc0_ = _loc8_) !== "en")
               {
                  if(_loc0_ !== "uk")
                  {
                     this.switchLanguage(_loc8_);
                     this.api.datacenter.Basics.aks_detected_country = _loc8_.toUpperCase();
                     this.api.datacenter.Basics.aks_community_id = this.getCommunityFromCountry(_loc8_.toUpperCase());
                     this.saveCommunityAndCountry();
                  }
                  else
                  {
                     this.switchLanguage("en");
                     this.api.datacenter.Basics.aks_detected_country = "UK";
                     this.api.datacenter.Basics.aks_community_id = 1;
                     this.saveCommunityAndCountry();
                  }
               }
               else
               {
                  this.switchLanguage("en");
                  this.api.datacenter.Basics.aks_detected_country = _loc8_.toUpperCase();
                  this.api.datacenter.Basics.aks_community_id = 2;
                  this.saveCommunityAndCountry();
               }
               break;
            }
            var _loc9_ = oEvent.target.params.url;
            if(_loc9_ != undefined && _loc9_ != "")
            {
               this.getURL(_loc9_,"_blank");
               break;
            }
            break;
      }
   }
   function onRSSLoadError(oEvent)
   {
      ank.utils.Logger.err("Impossible de charger le fichier RSS");
   }
   function onBadRSSFile(oEvent)
   {
      ank.utils.Logger.err("Fichier RSS invalide");
   }
   function onRSSLoaded(oEvent)
   {
      var _loc3_ = ank.utils.rss.RSSLoader(oEvent.target);
      var _loc4_ = new ank.utils.ExtendedArray();
      _loc4_.pushAll(_loc3_.getChannels()[0].getItems());
      this._lstNews.dataProvider = _loc4_;
   }
   function onGifts(oLoadVars, bSuccess)
   {
      var _loc5_ = 0;
      if(bSuccess && !_global.CONFIG.isStreaming)
      {
         var _loc6_ = this.createEmptyMovieClip("_mcMaskGift",this.getNextHighestDepth());
         with(_loc6_)
         {
            beginFill(0,100);
            moveTo(43,400);
            lineTo(703,400);
            lineTo(703,500);
            lineTo(43,500);
            lineTo(43,400);
         }
         this._mcGifts.setMask(_loc6_);
         _loc5_ = Number(oLoadVars.c);
         this._aGiftsURLs = new ank.utils.ExtendedArray();
         var _loc7_ = 1;
         while(_loc7_ <= _loc5_)
         {
            var _loc8_ = ank.gapi.controls.Button(this._mcGifts.attachMovie("Button","btn" + _loc7_,_loc7_,{_x:(_loc7_ - 1) * 131,_width:110,_height:92,backgroundDown:"ButtonTransparentUp",backgroundUp:"ButtonTransparentUp",styleName:"none"}));
            _loc8_.addEventListener("over",this);
            _loc8_.addEventListener("out",this);
            _loc8_.addEventListener("click",this);
            _loc8_.params = {description:oLoadVars["d" + _loc7_],url:oLoadVars["u" + _loc7_]};
            this._aGiftsURLs.push({id:_loc7_,url:oLoadVars["g" + _loc7_]});
            var _loc9_ = ank.gapi.controls.Loader(this._mcGifts.attachMovie("GAPILoader","ldr" + _loc7_,_loc7_ + 100,{_x:(_loc7_ - 1) * 131,_width:110,_height:92}));
            _loc9_.addEventListener("error",this);
            _loc9_.contentPath = dofus.Constants.GIFTS_PATH + oLoadVars["g" + _loc7_];
            _loc7_ += 1;
         }
         if(_loc5_ > 5)
         {
            this._mcArrowRight.gotoAndPlay("on");
         }
      }
      if(_loc5_ == 0 || !bSuccess)
      {
         this._mcArrowLeft._visible = false;
         this._mcArrowRight._visible = false;
         this._mcNoGiftsBanner._visible = true;
      }
   }
   function onEnterFrame()
   {
      if(this._ymouse > 400 && this._ymouse < 500)
      {
         var _loc2_ = 742 / 2 - this._xmouse;
         if(Math.abs(_loc2_) > 300)
         {
            var _loc3_ = this._mcGifts._x + _loc2_ / 40;
            if(_loc2_ > 0)
            {
               if(_loc3_ > 55)
               {
                  this._mcGifts._x = 55;
                  this._mcArrowLeft.gotoAndStop("off");
                  if(this._mcArrowRight._currentframe == 1)
                  {
                     this._mcArrowRight.gotoAndPlay("on");
                  }
               }
               else
               {
                  this._mcGifts._x = _loc3_;
                  if(this._mcArrowLeft._currentframe == 1)
                  {
                     this._mcArrowLeft.gotoAndPlay("on");
                  }
                  if(this._mcArrowRight._currentframe == 1)
                  {
                     this._mcArrowRight.gotoAndPlay("on");
                  }
               }
            }
            else if(_loc3_ + this._mcGifts._width < 690)
            {
               this._mcGifts._x = 690 - this._mcGifts._width;
               this._mcArrowRight.gotoAndStop("off");
               if(this._mcArrowLeft._currentframe == 1)
               {
                  this._mcArrowLeft.gotoAndPlay("on");
               }
            }
            else
            {
               this._mcGifts._x = _loc3_;
               if(this._mcArrowLeft._currentframe == 1)
               {
                  this._mcArrowLeft.gotoAndPlay("on");
               }
               if(this._mcArrowRight._currentframe == 1)
               {
                  this._mcArrowRight.gotoAndPlay("on");
               }
            }
         }
      }
   }
   function over(oEvent)
   {
      switch(oEvent.target._name)
      {
         case "_mcPurple":
            this.gapi.showTooltip(this.api.lang.getText("PURPLE_DOFUS"),oEvent.target,-50);
            break;
         case "_mcEmerald":
            this.gapi.showTooltip(this.api.lang.getText("EMERALD_DOFUS"),oEvent.target,-50);
            break;
         case "_mcTurquoise":
            this.gapi.showTooltip(this.api.lang.getText("TURQUOISE_DOFUS"),oEvent.target,-50);
            break;
         case "_mcEbony":
            this.gapi.showTooltip(this.api.lang.getText("EBONY_DOFUS"),oEvent.target,-50);
            break;
         case "_mcIvory":
            this.gapi.showTooltip(this.api.lang.getText("IVORY_DOFUS"),oEvent.target,-50);
            break;
         case "_mcOchre":
            this.gapi.showTooltip(this.api.lang.getText("OCHRE_DOFUS"),oEvent.target,-50);
            break;
         case "_mcInfoAccount":
            this.gapi.showTooltip(this.api.lang.getText("LOGIN_USERNAME_TOOLTIP"),oEvent.target,-40);
            break;
         default:
            if(String(oEvent.target._name).substring(0,7) == "_mcFlag")
            {
               var _loc3_ = String(oEvent.target._name).substr(7,2);
               var _loc4_ = this.api.lang.getText("LANGUAGE_" + _loc3_);
               this.gapi.showTooltip(_loc4_,this["_mcMask" + _loc3_],-20);
               break;
            }
            this.gapi.showTooltip(oEvent.target.params.description,oEvent.target,-40);
            break;
      }
   }
   function out(oEvent)
   {
      this.gapi.hideTooltip();
   }
   function onEvolutionsPostCount(oLoadVars)
   {
      var _loc3_ = SharedObject.getLocal(dofus.Constants.OPTIONS_SHAREDOBJECT_NAME);
      this._nForumEvolutionsPostCount = Number(oLoadVars.c);
      var _loc4_ = _loc3_.data.forumEvolutions;
      if(this._nForumEvolutionsPostCount > _loc4_ || _loc4_ == undefined)
      {
         this._mcEvolutionsHighlight._visible = true;
         this._mcEvolutionsHighlight.play();
      }
   }
   function onServersStatePostCount(oLoadVars)
   {
      var _loc3_ = SharedObject.getLocal(dofus.Constants.OPTIONS_SHAREDOBJECT_NAME);
      this._nForumServersStatePostCount = Number(oLoadVars.c);
      var _loc4_ = _loc3_.data.forumServersState;
      if(this._nForumServersStatePostCount > _loc4_ || _loc4_ == undefined)
      {
         this._mcServersStateHighlight._visible = true;
         this._mcServersStateHighlight.play();
      }
   }
   function onData()
   {
      var _loc2_ = "<font color=\"#EBE3CB\">";
      var _loc3_ = 0;
      while(_loc3_ < this._siServerStatus.problems.length)
      {
         var _loc4_ = this._siServerStatus.problems[_loc3_];
         _loc2_ += _loc4_.date + "\n";
         _loc2_ += " <b>" + _loc4_.type + "</b>\n";
         _loc2_ += " <i>" + this.api.lang.getText("STATE_WORD") + "</i>: " + _loc4_.status + "\n";
         _loc2_ += " <i>" + this.api.lang.getText("INVOLVED_SERVERS") + "</i>: " + _loc4_.servers.join(", ") + "\n";
         _loc2_ += " <i>" + this.api.lang.getText("HISTORY_WORD") + "</i>:\n";
         var _loc5_ = 0;
         while(_loc5_ < _loc4_.history.length)
         {
            _loc2_ += "  <b>" + _loc4_.history[_loc5_].hour + "</b>";
            if(_loc4_.history[_loc5_].title != "undefined")
            {
               _loc2_ += " : " + _loc4_.history[_loc5_].title + "\n   ";
            }
            else
            {
               _loc2_ += " - ";
            }
            if(_loc4_.history[_loc5_].content != undefined)
            {
               _loc2_ += _loc4_.history[_loc5_].content;
               if(!_loc4_.history[_loc5_].translated)
               {
                  _loc2_ += this.api.lang.getText("TRANSLATION_IN_PROGRESS");
               }
            }
            _loc2_ += "\n";
            _loc5_ += 1;
         }
         _loc2_ += "\n";
         _loc3_ += 1;
      }
      _loc2_ += "</font>";
      this._taServerStatus.text = _loc2_;
      if(this._siServerStatus.isOnFocus)
      {
         this.showServerStatus();
         this._bGoToStatusIsShown = true;
      }
      else if(this._siServerStatus.problems.length > 0)
      {
         this.showGoToStatus();
      }
      else
      {
         this.hideGoToStatus();
      }
   }
   function error(oEvent)
   {
      var _loc3_ = oEvent.target._name.substr(3);
      var _loc4_ = this._aGiftsURLs.findFirstItem("id",_loc3_).item.url;
      this._mcGifts["ldr" + _loc3_].removeEventListener("error",this);
      this._mcGifts["ldr" + _loc3_].contentPath = _loc4_;
   }
}
